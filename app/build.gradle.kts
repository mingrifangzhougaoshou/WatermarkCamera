import com.android.build.gradle.internal.api.BaseVariantOutputImpl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.gradle.api.tasks.bundling.Zip

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.room)
    id("google.jenkins") version "1.0.7.38"
    id("com.google.devtools.ksp") version "2.2.0-2.0.2"
}
// 根项目下定义全局时间戳（避免每个变体重复生成）
val buildTime by extra { SimpleDateFormat("yyyyMMdd_HHmm").format(Date()) }
// 项目默认值（可统一配置）
val defaultAppName by extra { "万能遥控器" }
val defaultVersionName by extra { "1.0.0" }
val defaultVersionCode by extra { 1 }

val envAppName = (project.findProperty("APP_NAME") as? String)?.takeIf { it.isNotBlank() }
val envVersionName =
    (project.findProperty("APP_VERSION_NAME") as? String)?.takeIf { it.isNotBlank() }
val envVersionCode = (project.findProperty("APP_VERSION_CODE") as? String)?.toIntOrNull()

// 最终生效值
val appName by extra { envAppName ?: defaultAppName }
val appVersionName by extra { envVersionName ?: defaultVersionName }
val appVersionCode by extra { envVersionCode ?: defaultVersionCode }
android {
    namespace = "com.dream.scaffold"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dream.scaffold"
        minSdk = 24
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
        multiDexEnabled = true
        // 指定主Dex文件包含的类的正则表达式模式(后期抽空写自定义加固用到)
//        primaryDexPattern ="com.example..*"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        /*公司内部定义,每个app都有唯一的id*/
        manifestPlaceholders["APP_ID"] = "YeVVRPZnVYcR7h5417Xie49dR455Pd"
        /*友盟渠道,打渠道包会自动覆盖defaultConfig中的manifestPlaceholders["UMENG_CHANNEL"]值*/
        manifestPlaceholders["UMENG_CHANNEL"] = "official"
        /*友盟key*/
        manifestPlaceholders["UMENG_KEY"] = "684a78fdbc47b67d8383eac2"

        /*************************************start 广告定义**************************************************/
        /*todo 优化点:目前需要开发自己去配置,流程重复繁杂,copy容易出错,后期考虑自动化的方式去优化提效*/
        /*广告服务商定义,app在广告服务商定义的id*/
        manifestPlaceholders["AD_APP_ID"] = "5710554"
        /*广告服务商定义,app在广告服务商定义的name*/
        manifestPlaceholders["AD_APP_NAME"] = appName
        /*开屏广告---一般是启动页广告的id*/
        manifestPlaceholders["AD_FULL_SCREEN"] = "103520860"
        /*激励视屏广告----一般带有奖励用户性质的广告*/
        manifestPlaceholders["AD_MOTIVATIONAL_VIDEO"] = "103519459"
        /*插全屏 插半屏?*/
        manifestPlaceholders["AD_HALF_SCREEN"] = "103519551"
        /*轮播广告*/
        manifestPlaceholders["AD_BANNER"] = "103520563"
        /*信息流广告*/
        manifestPlaceholders["AD_INFOR_STREAM"] = "103519736"
        /*adspark 根据业务需要添加,如无特定需求,保留空字符*/
        manifestPlaceholders["AD_SPARK"] = ""
        /**************************************** end **********************************************************/
        resValue("string", "app_name", defaultAppName)
        signingConfigs {
            create("releaseConfig") {
                storeFile = file(project.property("signingStoreFile") as String)
                storePassword = project.property("signingStorePassword") as String
                keyAlias = project.property("signingKeyAlias") as String
                keyPassword = project.property("signingKeyPassword") as String
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isJniDebuggable = false
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("releaseConfig")
            resValue("bool", "is_debug", "false")
        }
        // 调试版本
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            isJniDebuggable = true
            signingConfig = signingConfigs.getByName("releaseConfig")
            resValue("bool", "is_debug", "true")
        }
    }
    room {
        schemaDirectory("$projectDir/schemas")
    }
    buildTypes.configureEach {
        envAppName?.let { name -> resValue("string", "app_name", name) }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        viewBinding = true
        dataBinding = false
    }
    // 多渠道打包配置，给清单文件传递渠道参数
    flavorDimensions += "channel"
    productFlavors {
        create("dev") {
            dimension = "channel"
            //todo 样例,以后多渠道修改app名称改这里,避免文件夹和文件的创建
            resValue("string", "app_name", "锁屏-vivo")
            manifestPlaceholders["UMENG_CHANNEL"] = "test"
        }
        create("huawei") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "huawei"
        }
        create("xiaomi") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "xiaomi"
        }
        create("oppo") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "oppo"
        }
        create("vivo") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "vivo"
        }
        create("qq") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "qq"
        }
        create("honor") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "honor"
        }
        create("baidu") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "baidu"
        }
        create("toutiao") {
            dimension = "channel"
            manifestPlaceholders["UMENG_CHANNEL"] = "toutiao"
        }
        // 可根据需要继续添加其他渠道
    }
    applicationVariants.all {
        val variant = this
        val flavorName = variant.flavorName // 格式: dimensionAChannelHuawei
        val buildType = variant.buildType.name
        val version = variant.versionName.replace(".", "_") // 替换版本号中的点

        // 处理 APK 输出
        variant.outputs.all {
            val output = this as BaseVariantOutputImpl
            val apkName =
                "${appName}_${flavorName}_${buildType}_apk_${buildTime}_v${version}_${versionCode}.apk"
            output.outputFileName = apkName
        }
        // 处理 App Bundle 输出（推荐用下面方式）
        tasks.matching { it.name == "bundle${flavorName.capitalize()}${buildType.capitalize()}" }
            .configureEach {
                doLast {
                    val bundleDir =
                        "${buildDir}/outputs/bundle/${flavorName}${buildType.capitalize()}/"
                    val bundleFiles =
                        file(bundleDir).listFiles { _, name -> name.endsWith(".aab") }
                    bundleFiles?.forEach { file ->
                        val bundleName =
                            "${appName}_${flavorName}_${buildType}_bundle_${buildTime}_v$version.aab"
                        file.renameTo(File(file.parent, bundleName))
                    }
                }
            }
    }
    // 只包含 arm64-v8a 架构
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a")
            isUniversalApk = false
        }
    }
}
androidComponents {
    onVariants { variant ->
        envVersionCode?.let { code ->
            variant.outputs.forEach { it.versionCode.set(code) }
        }
        envVersionName?.let { name ->
            variant.outputs.forEach { it.versionName.set(name) }
        }
    }
}
dependencies {
    implementation("com.dream:commonlib:1.0.1.59")
    ksp("androidx.room:room-compiler:2.7.2")
}