plugins {
    id("net.fabricmc.fabric-loom") version "1.20.2"
}

group = "zbs"
version = "1.10.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// 총기 규칙과 통신 형식은 서버와 같은 소스를 쓴다.
sourceSets.main {
    java.srcDir("../core/src/main/java")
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
    // 총 모델. 서버가 따로 내려주지 않아도 되게 모드에 넣는다.
    from("../resourcepack") { include("assets/**") }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}

tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}
