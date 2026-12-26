plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
}

group = "zbs"
version = "0.1.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// 총기 규칙과 통신 형식은 서버와 같은 소스를 쓴다.
sourceSets.main {
    java.srcDir("../core/src/main/java")
    java.exclude("zbs/core/loot/**", "zbs/core/noise/**", "zbs/core/zombie/**", "zbs/core/zone/**")
}

dependencies {
    minecraft("com.mojang:minecraft:26.4")
    implementation("net.fabricmc:fabric-loader:0.20.1")
    implementation("net.fabricmc.fabric-api:fabric-api:0.170.1+26.4.1")
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("fabric.mod.json") { expand("version" to version) }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
