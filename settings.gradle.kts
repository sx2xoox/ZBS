rootProject.name = "ZBS"

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Maven Central 의존성까지 함께 중계한다.
        maven("https://repo.papermc.io/repository/maven-public/")
        mavenCentral()
    }
}

include("core", "plugin")
