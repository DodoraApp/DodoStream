package app.dodora.dodostream.core.model.tracks

import kotlin.jvm.JvmInline

/**
 * The language of a sound track or of subtitles. [tag] is an ISO 639-1 code such as `de`, a longer code where there is no
 * short one (`yue`), or one of the three variants people choose between: `pt-BR`, `es-419`, `zh-Hant`. [tag] is stored.
 */
@JvmInline
value class TrackLanguage(
    val tag: String,
) {
    /** Without the variant: the profile languages know none. */
    val code: String get() = tag.substringBefore('-')

    companion object {
        /**
         * Reads what files and add-ons send: `ger`, `deu`, `de-AT`, `pob`, `English (SDH)`, `Deutsch`. Null if it names no
         * language, like `und`.
         */
        fun of(raw: String?): TrackLanguage? {
            val text = raw?.trim()?.lowercase()?.replace('_', '-') ?: return null
            return ofTag(text) ?: ofName(text) ?: codes[words(text).firstOrNull()]?.let(::TrackLanguage)
        }

        /** Only names count, because a free text may begin with a word that is also a code. */
        internal fun ofName(text: String): TrackLanguage? {
            val words = words(text.lowercase())
            val name = words.firstNotNullOfOrNull { names[it] } ?: return null
            return variant(TrackLanguage(name).code, words) ?: TrackLanguage(name)
        }

        private fun ofTag(text: String): TrackLanguage? {
            val parts = text.split('-')
            val code = codes[parts.first()] ?: return null
            if (parts.any { part -> part.isEmpty() || part.length > 8 || !part.all { it in 'a'..'z' || it in '0'..'9' } }) return null
            // Latin America has twenty countries and Spain is the only other one.
            val isLatinAmerican = code == "es" && parts.drop(1).any { it != "es" && (it.length == 2 || it == "419") }
            return if (isLatinAmerican) TrackLanguage(LATIN_AMERICAN) else variant(code, parts.drop(1)) ?: TrackLanguage(code)
        }

        private fun variant(
            code: String,
            words: List<String>,
        ): TrackLanguage? =
            when {
                code == "pt" && words.any { it in brazilian } -> TrackLanguage(BRAZILIAN)
                code == "es" && words.any { it in latinAmerican } -> TrackLanguage(LATIN_AMERICAN)
                code == "zh" && words.any { it in traditional } -> TrackLanguage(TRADITIONAL)
                else -> null
            }

        /** Whether [word] says only which language it is. */
        internal fun isAboutLanguage(word: String) =
            word in codes || word in names || word in brazilian || word in latinAmerican || word in traditional || word in fillers
    }
}

internal fun words(text: String): List<String> = text.lowercase().split { !it.isLetterOrDigit() }

private inline fun String.split(isGap: (Char) -> Boolean): List<String> {
    val found = mutableListOf<String>()
    var start = -1
    forEachIndexed { index, char ->
        if (isGap(char)) {
            if (start >= 0) found += substring(start, index)
            start = -1
        } else if (start < 0) {
            start = index
        }
    }
    if (start >= 0) found += substring(start)
    return found
}

private const val BRAZILIAN = "pt-BR"
private const val LATIN_AMERICAN = "es-419"
private const val TRADITIONAL = "zh-Hant"

private val brazilian = setOf("br", "brazil", "brazilian", "brasil", "brasileiro", "brasilianisch")
private val latinAmerican = setOf("419", "la", "latin", "latam", "latino", "latina", "latinoamérica", "latinoamericano", "lateinamerika")
private val traditional = setOf("hant", "tw", "hk", "mo", "traditional", "taiwan", "hong", "繁體", "繁体", "繁中")

private val fillers =
    setOf("subtitles", "subtitle", "subs", "sub", "full", "simplified", "hans", "america", "american", "european", "castilian", "kong")

/** ISO 639-1, then ISO 639-2 (both forms where there are two), then what else is in use for the same language. */
private val codes: Map<String, String> =
    """
    aa aar,ab abk,ae ave,af afr,ak aka,am amh,an arg,ar ara arb arz ary,as asm,av ava,ay aym,az aze azj,ba bak,be bel,bg bul,
    bi bis,bm bam,bn ben,bo bod tib,br bre,bs bos,ca cat,ce che,ch cha,co cos,cr cre,cs ces cze,cu chu,cv chv,cy cym wel,
    da dan,de deu ger,dv div,dz dzo,ee ewe,el ell gre,en eng,eo epo,es spa spn,et est ekk,eu eus baq,fa fas per pes prs,ff ful,
    fi fin,fj fij,fo fao,fr fra fre,fy fry,ga gle,gd gla,gl glg,gn grn gug,gu guj,gv glv,ha hau,he heb iw,hi hin,ho hmo,
    hr hrv scr,ht hat,hu hun,hy hye arm,hz her,ia ina,id ind in,ie ile,ig ibo,ii iii,ik ipk,io ido,is isl ice,it ita,iu iku,
    ja jpn jp,jv jav,ka kat geo,kg kon,ki kik,kj kua,kk kaz,kl kal,km khm,kn kan,ko kor,kr kau,ks kas,ku kur ckb kmr,kv kom,kw cor,
    ky kir,la lat,lb ltz,lg lug,li lim,ln lin,lo lao,lt lit,lu lub,lv lav lvs,mg mlg plt,mh mah,mi mri mao,mk mkd mac,ml mal,
    mn mon khk,mr mar,ms msa may zsm,mt mlt,my mya bur,na nau,nd nde,ne nep npi,ng ndo,nl nld dut,no nor nb nob nn nno,nr nbl,
    nv nav,ny nya,oc oci,oj oji,om orm,or ori ory,os oss,pa pan,pi pli,pl pol,ps pus,pt por pom,qu que quz,rm roh,rn run,
    ro ron rum mo mol,ru rus,rw kin,sa san,sc srd,sd snd,se sme,sg sag,sh hbs,si sin,sk slk slo,sl slv,sm smo,sn sna,so som,
    sq sqi alb als,sr srp scc mne cnr,ss ssw,st sot,su sun,sv swe,sw swa swh,ta tam,te tel,tg tgk,th tha,ti tir,tk tuk,
    tl tgl fil,tn tsn,to ton,tr tur,ts tso,tt tat,tw twi,ty tah,ug uig,uk ukr,ur urd,uz uzb uzn,ve ven,vi vie,vo vol,wa wln,
    wo wol,xh xho,yi yid ji,yo yor,yue,za zha,zh zho chi cmn zhe zhs chs,zu zul,ast,pt-BR pob pb,es-419 spl ea,zh-Hant zht cht
    """.toLookup()

/** In English, in the language itself and in the languages of the app. */
private val names: Map<String, String> =
    """
    ar arabic العربية عربي arabisch árabe,bg bulgarian български bulgarisch búlgaro,bn bengali বাংলা,bs bosnian bosanski bosnisch,
    ca catalan català katalanisch catalán catalão,cs czech čeština česky tschechisch checo tcheco,da danish dansk dänisch dinamarquês,
    de german deutsch alemán alemão allemand,el greek ελληνικά griechisch griego grego,en english englisch inglés inglês anglais,
    es spanish español espanol castellano spanisch espanhol espagnol,et estonian eesti estnisch,eu basque euskara baskisch,
    fa persian farsi فارسی persisch,fi finnish suomi finnisch finlandês,fr french français francais französisch francés francês,
    gl galician galego galicisch,he hebrew עברית hebräisch hebraico,hi hindi हिन्दी हिंदी,hr croatian hrvatski kroatisch croata,
    hu hungarian magyar ungarisch húngaro,hy armenian հայերեն,id indonesian indonesia indonesisch indonésio,
    is icelandic íslenska isländisch,it italian italiano italienisch italien,ja japanese 日本語 japanisch japonés japonês japonais,
    ka georgian ქართული,ko korean 한국어 koreanisch coreano,lt lithuanian lietuvių litauisch lituano,lv latvian latviešu lettisch letão,
    mk macedonian македонски mazedonisch,ml malayalam മലയാളം,ms malay melayu malaiisch malaio,
    nl dutch nederlands niederländisch flemish holandés holandês,no norwegian norsk bokmål nynorsk norwegisch norueguês,
    pl polish polski polnisch polaco polonês,pt portuguese português portugues portugiesisch portugués,
    pt-BR brazilian brasileiro,ro romanian română rumänisch romeno,ru russian русский russisch ruso russo,
    sk slovak slovenčina slovensky slowakisch eslovaco,sl slovenian slovene slovenščina slowenisch esloveno,
    sq albanian shqip albanisch,sr serbian српски srpski serbisch sérvio montenegrin,sv swedish svenska schwedisch sueco,
    ta tamil தமிழ்,te telugu తెలుగు,th thai ไทย thailändisch tailandês,tl tagalog filipino,tr turkish türkçe turkce türkisch turco,
    uk ukrainian українська ukrainisch ucraniano,ur urdu اردو,vi vietnamese việt vietnamesisch vietnamita,yue cantonese 粵語 粤语 kantonesisch,
    zh chinese mandarin 中文 简体中文 簡體中文 简体 国语 普通话 chinesisch chino chinês,zh-Hant 繁體中文 繁体中文 繁體 繁体 國語
    """.toLookup()

/** The first word of an entry is its result, and every word of the entry leads to it. */
private fun String.toLookup(): Map<String, String> =
    buildMap {
        for (entry in this@toLookup.split(',')) {
            val all = entry.trim().split(' ').filter { it.isNotEmpty() }
            all.forEach { if (it !in this) put(it.lowercase(), all.first()) }
        }
    }
