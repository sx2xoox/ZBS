val paperApi = "io.papermc.paper:paper-api:26.4.build.71-alpha"

dependencies {
    implementation(project(":core"))
    compileOnly(paperApi)
    testImplementation(paperApi)
}

val resourcePack by tasks.registering(Zip::class) {
    from(rootProject.layout.projectDirectory.dir("resourcepack"))
    archiveFileName.set("zbs-pack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("pack"))
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("paper-plugin.yml") { expand("version" to version) }
    from(resourcePack)
}

tasks.jar {
    archiveBaseName.set("ZBS")
    from(project(":core").sourceSets.main.map { it.output })
}
