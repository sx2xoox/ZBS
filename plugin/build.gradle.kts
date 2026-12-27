val paperApi = "io.papermc.paper:paper-api:26.4.build.71-alpha"

dependencies {
    implementation(project(":core"))
    compileOnly(paperApi)
    testImplementation(paperApi)
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filesMatching("paper-plugin.yml") { expand("version" to version) }
}

tasks.jar {
    archiveBaseName.set("ZBS")
    from(project(":core").sourceSets.main.map { it.output })
}
