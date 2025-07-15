项目介绍:
该项目为脚手架工程,用来快速开发,统一逻辑,同步依赖,方便后续开发维护

开发流程:
1.下载该项目后,修改当前项目根目录的名称为你要开发项目的自定义英文名,同时修改settings.gradle.kts的rootProject.name 二者相同
2.app目录下的build.gradle.kts文件修改namespace applicationId以及src/main/java目录下的包名,三者需要一致,包名产品会给你分配,val appName by extra { "万能遥控器" },换成自己app的名称
3.app目录下的build.gradle.kts文件对manifestPlaceholders预留的属性值,进行全部替换,替换值由产品给你
4.app目录下的build.gradle.kts文件对依赖进行更新到最新版本,如不清楚最新版本,联系billy.
5.将当前项目的脚手架git地址改成billy给你分配的地址
6.脚手架一些代码主要用来做一些简单的演示,并非真实的接口,同时提供了底部导航模块,可以根据自己的项目按需取用,脚手架里的代码可以全部删除,但建议先熟悉下,有一些是通用的

