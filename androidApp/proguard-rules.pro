# Ktor's server asks whether a debugger of the IDE is attached. Android does not have these classes, and Ktor expects that.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean
