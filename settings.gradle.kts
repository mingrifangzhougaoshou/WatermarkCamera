pluginManagement {
    repositories {
        maven {
            isAllowInsecureProtocol = true
            setUrl("http://192.168.1.188:8081/repository/maven-public/")
            credentials {
                username = "Dev"
                password = "888888"
            }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven {
            isAllowInsecureProtocol = true
            setUrl("http://192.168.1.188:8081/repository/maven-public/")
            credentials {
                username = "Dev"
                password = "888888"
            }
        }
//        google()
    }
}

rootProject.name = "scaffold"
include(":app")
 