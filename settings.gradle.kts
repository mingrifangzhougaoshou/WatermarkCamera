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

rootProject.name = "WatermarkCamera"
include(":app")

//jzyh=合肥介子映画科技有限公司
//gqzl=合肥光启智联科技有限公司
//fywh=合肥奋翼文化传媒有限公司
//zhwx=合肥志慧无线科技有限公司
//smzt=合肥森梦智投科技有限公司
//sdkj=合肥熵动科技有限公司
//xykj=湖北省星遥科技有限公司
//xykjfirst=湖北省星遥科技有限公司第一分公司
//hzyyg=杭州影月阁科技有限公司
//hfcmmw=合肥乘梦无限科技有限公司
//hfczc=合肥赤子诚科技有限公司
//hbgyy=湖北光翼芸科技有限公司
//ncsf=南昌桑馈科技有限公司
//njxr=南京序然科技有限公司
//shsyy=上海数逸芸科技有限公司

 