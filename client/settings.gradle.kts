// 서버와 따로 빌드한다: ./gradlew -p client build
pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        gradlePluginPortal()
    }
}

rootProject.name = "zbs-client"
