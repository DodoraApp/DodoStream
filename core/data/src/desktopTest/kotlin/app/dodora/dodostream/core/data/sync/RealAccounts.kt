package app.dodora.dodostream.core.data.sync

import app.dodora.dodostream.core.model.DodoJson
import app.dodora.dodostream.core.model.library.TitleKind
import app.dodora.dodostream.core.model.sync.TrackingService
import io.ktor.client.request.setBody
import io.ktor.http.takeFrom
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okio.FileSystem
import okio.Path.Companion.toPath
import kotlin.test.assertEquals

internal const val VERSION = "0.1.0"

/** A test account from the local file, see `docs/test-setup.md`. */
internal abstract class RealAccount(
    val service: TrackingService,
    protected val http: ServiceHttp,
) {
    private val name = "${service.key}-robot"
    private val file = System.getProperty("dodo.testAccounts").toPath()
    val clientId: String = System.getProperty("dodo.${service.key}ClientId")
    private val robot = read().getValue(name).jsonObject

    /** Only the maintainer's word in the local file allows it. */
    val mayBeEmptied = robot["mayBeEmptied"]?.jsonPrimitive?.boolean == true
    var tokens =
        Tokens(
            robot.getValue("access").jsonPrimitive.content,
            robot.getValue("refresh").jsonPrimitive.content,
            robot.getValue("expiresAt").jsonPrimitive.long,
        )
        private set
    val session =
        object : ServiceSession {
            override suspend fun <T> request(block: suspend (String) -> T): T = block(tokens.access)
        }

    abstract val client: ServiceClient

    /** How many entries the account holds. */
    abstract suspend fun size(): Int

    abstract suspend fun empty()

    /** Who is signed in. It must be the user the file names. */
    suspend fun open(): ServiceAccount {
        // A run that broke off may have left a void access behind.
        if (runCatching { client.account(session) }.isFailure) renew()
        return client.account(session).also { assertEquals(robot["user"]?.jsonPrimitive?.content, it.name, "the signed-in user") }
    }

    private fun read() = DodoJson.decodeFromString(JsonObject.serializer(), FileSystem.SYSTEM.read(file) { readUtf8() })

    suspend fun renew() {
        tokens = client.refresh(tokens)
        val renewed =
            mapOf(
                "access" to JsonPrimitive(tokens.access),
                "refresh" to JsonPrimitive(tokens.refresh),
                "expiresAt" to JsonPrimitive(tokens.expiresAt),
            )
        val all = JsonObject(read() + (name to JsonObject(robot + renewed)))
        // In place, so it stays readable for the owner alone.
        FileSystem.SYSTEM.write(file) { writeUtf8(DodoJson.encodeToString(JsonObject.serializer(), all)) }
    }
}

internal class TraktAccount(
    http: ServiceHttp,
) : RealAccount(TrackingService.Trakt, http) {
    override val client = TraktClient(http, clientId, "DodoStream/$VERSION", System::currentTimeMillis)

    override suspend fun size(): Int = held().let { (plays, list) -> plays.sumOf { it.plays.size } + list.size }

    private suspend fun held(): Pair<List<RemoteTitle>, List<RemoteTitle>> {
        val all = client.pull(session, null, thorough = true, inDoubt = emptySet())
        return all?.plays?.titles.orEmpty() to all?.list?.titles.orEmpty()
    }

    override suspend fun empty() {
        val (plays, list) = held()
        val entries = plays.flatMap { title -> title.plays.map { "${title.id}:${it.key}" } }
        if (entries.isNotEmpty()) {
            val all = Outgoing(1, TitleKind.Movie, emptyList(), "", null, remoteKeys = entries)
            client.send(session, null, ChangeKind.RemovePlays, listOf(all))
        }
        if (list.isNotEmpty()) {
            val all = list.mapIndexed { index, title -> Outgoing(index.toLong(), title.kind, title.ids, "", null) }
            client.send(session, null, ChangeKind.RemoveFromList, all)
        }
        if (entries.isNotEmpty() || list.isNotEmpty()) assertEquals(0, size(), "left in the account")
    }
}

internal class SimklAccount(
    http: ServiceHttp,
) : RealAccount(TrackingService.Simkl, http) {
    override val client = SimklClient(http, clientId, VERSION, "DodoStream/$VERSION", System::currentTimeMillis)

    override suspend fun size() = simklIds().values.sumOf { it.size }

    private suspend fun library(vararg options: Pair<String, String>): JsonObject {
        val answer =
            http.get {
                url.takeFrom("https://api.simkl.com/sync/all-items")
                (options.toList() + listOf("client_id" to clientId, "app-name" to "dodostream", "app-version" to VERSION))
                    .forEach { (name, value) -> url.parameters.append(name, value) }
                headers.append("User-Agent", "DodoStream/$VERSION")
                headers.append("Authorization", "Bearer ${tokens.access}")
            }
        return answer.read(JsonElement.serializer()) as? JsonObject ?: JsonObject(emptyMap())
    }

    private fun JsonObject.entries(kind: String): JsonArray = this[kind] as? JsonArray ?: JsonArray(emptyList())

    /** Every title of the account by its own ID. */
    private suspend fun simklIds(): Map<String, List<JsonPrimitive>> {
        val all = library("extended" to "simkl_ids_only")
        return KINDS.associateWith { kind ->
            all.entries(kind).map { item ->
                val media = item.jsonObject.values.filterIsInstance<JsonObject>().first { "ids" in it }
                media.getValue("ids").jsonObject.let { it["simkl"] ?: it.getValue("simkl_id") }.jsonPrimitive
            }
        }
    }

    override suspend fun empty() {
        val ids = simklIds()
        if (ids.values.all { it.isEmpty() }) return
        val body =
            buildJsonObject {
                val groups = mapOf("movies" to ids.getValue("movies"), "shows" to ids.getValue("shows") + ids.getValue("anime"))
                groups.forEach { (name, list) ->
                    putJsonArray(name) { list.forEach { id -> addJsonObject { putJsonObject("ids") { put("simkl", id) } } } }
                }
            }
        val answer =
            http.post {
                url.takeFrom("https://api.simkl.com/sync/history/remove")
                listOf("client_id" to clientId, "app-name" to "dodostream", "app-version" to VERSION)
                    .forEach { (name, value) -> url.parameters.append(name, value) }
                headers.append("User-Agent", "DodoStream/$VERSION")
                headers.append("Authorization", "Bearer ${tokens.access}")
                headers.append("Content-Type", "application/json")
                setBody(body.toString())
            }
        check(answer.isSuccess) { "The account could not be emptied: ${answer.status}" }
        assertEquals(0, simklIds().values.sumOf { it.size }, "left in the account")
    }

    private companion object {
        val KINDS = listOf("shows", "movies", "anime")
    }
}
