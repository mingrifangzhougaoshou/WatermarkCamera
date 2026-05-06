import com.android.build.gradle.internal.api.BaseVariantOutputImpl
import java.text.SimpleDateFormat
import java.util.Date
import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.room)
    alias(libs.plugins.google.jenkins)
    alias(libs.plugins.ksp)
}

// 根项目下定义全局时间戳（避免每个变体重复生成）
val buildTime by extra { SimpleDateFormat("yyyyMMdd_HHmm").format(Date()) }

data class ChannelTriple(val appName: String?, val versionName: String?, val versionCode: Int?)

fun Any?.asChannelTriple(): ChannelTriple {
    val map = this as? Map<*, *> ?: return ChannelTriple(null, null, null)
    val n = (map["appName"] as? String)
    val vn = (map["versionName"] as? String)
    val vc = when (val v = map["versionCode"]) {
        is Number -> v.toInt()
        is String -> v.toIntOrNull()
        else -> null
    }
    return ChannelTriple(n, vn, vc)
}

val channelJson by extra {
    val f = file("channel-config.json")
    if (f.exists()) JsonSlurper().parse(f) as Map<String, Any?> else emptyMap()
}
// 项目默认值（可统一配置）
val defaultAppName by extra { "水印相机自动打卡" }
val defaultVersionName by extra { "1.0.0" }
val defaultVersionCode by extra { 1 }
//公司主体,修改这个值即可切换项目对应的签名,值参考根目录settings.gradle.kts文件
val defaultCompanyMain by extra { "hzyyg" }

val envAppName = (project.findProperty("APP_NAME") as? String)?.takeIf { it.isNotBlank() }
val envVersionName =
    (project.findProperty("APP_VERSION_NAME") as? String)?.takeIf { it.isNotBlank() }
val envVersionCode = (project.findProperty("APP_VERSION_CODE") as? String)?.toIntOrNull()
val envAppChannelRaw = (project.findProperty("APP_CHANNEL") as? String)?.trim()?.lowercase()

// 最终生效值
var appName by extra { envAppName ?: defaultAppName }
val appVersionName by extra { envVersionName ?: defaultVersionName }
val appVersionCode by extra { envVersionCode ?: defaultVersionCode }
android {
    namespace = "com.hzyyg.syxjzddk"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hzyyg.syxjzddk"
        minSdk = 24
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
        multiDexEnabled = true
        // 指定主Dex文件包含的类的正则表达式模式(后期抽空写自定义加固用到)
//        primaryDexPattern ="com.example..*"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        /*公司内部定义,每个app都有唯一的id*/
        manifestPlaceholders["APP_ID"] = "1V202o0bn1onY3YTZ9Vo9Voe7TbXZi"
        /*友盟渠道,打渠道包会自动覆盖defaultConfig中的manifestPlaceholders["UMENG_CHANNEL"]值*/
        manifestPlaceholders["UMENG_CHANNEL"] = "official"
        /*友盟key*/
        manifestPlaceholders["UMENG_KEY"] = "69ce01679a7f376488b0f84b"

        /*************************************start 广告定义**************************************************/
        /*todo 优化点:目前需要开发自己去配置,流程重复繁杂,copy容易出错,后期考虑自动化的方式去优化提效*/
        /*广告服务商定义,app在广告服务商定义的id*/
        manifestPlaceholders["AD_APP_ID"] = "5807361"
        /*广告服务商定义,app在广告服务商定义的name*/
        manifestPlaceholders["AD_APP_NAME"] = appName
        /*开屏广告---一般是启动页广告的id*/
        manifestPlaceholders["AD_FULL_SCREEN"] = "103990930"
        /*激励视屏广告----一般带有奖励用户性质的广告*/
        manifestPlaceholders["AD_MOTIVATIONAL_VIDEO"] = "103519459"
        /*插全屏 插半屏?*/
        manifestPlaceholders["AD_HALF_SCREEN"] = "103991028"
        /*轮播广告*/
        manifestPlaceholders["AD_BANNER"] = "103520563"
        /*信息流广告*/
        manifestPlaceholders["AD_INFOR_STREAM"] = "103993723"
        /*adspark 根据业务需要添加,如无特定需求,保留空字符*/
        manifestPlaceholders["AD_SPARK"] = ""
        /**************************************** end **********************************************************/
        resValue("string", "app_name", defaultAppName)
        resValue("string", "email", email())
        signingConfigs {
            println("signingConfigs")
            create("releaseConfig") {
                storeFile = file(project.property("signingStoreFile") as String)
                storePassword = project.property("signingStorePassword") as String
                keyAlias = project.property("signingKeyAlias") as String
                keyPassword = project.property("signingKeyPassword") as String
            }
            if (!windows()) {
                create("releaseRemote") {
                    val signingMap = getRemoteSigningConfig(defaultCompanyMain)
                    storeFile = file(signingMap["signingStoreFile"]!!)
                    storePassword = signingMap["signingStorePassword"]
                    keyAlias = signingMap["signingKeyAlias"]
                    keyPassword = signingMap["signingKeyPassword"]
                }
            }
        }
        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isJniDebuggable = false
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (!windows()) {
                signingConfigs.getByName("releaseRemote")
            } else {
                signingConfigs.getByName("releaseConfig")
            }
            resValue("bool", "is_debug", "false")
        }
        // 调试版本
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            isJniDebuggable = true
            signingConfig = if (!windows()) {
                signingConfigs.getByName("releaseRemote")
            } else {
                signingConfigs.getByName("releaseConfig")
            }
            resValue("bool", "is_debug", "true")
        }
    }
    room {
        schemaDirectory("$projectDir/schemas")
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
            //todo 为适配打包机,禁止这里再写appname了
            //resValue("string", "app_name", "锁屏-vivo")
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
    productFlavors.all {
        val lower = name.lowercase()
        val channelIncludedByEnv = isChannelIncludedByEnv(lower, envAppChannelRaw)
        val channelTriple = (channelJson as Map<*, *>)[lower].asChannelTriple()
        val persistedName = channelTriple.appName
        val finalName = when {
            channelIncludedByEnv && envAppName != null -> envAppName
            persistedName != null -> persistedName
            else -> defaultAppName
        }
        resValue("string", "app_name", finalName)
    }
    applicationVariants.all {
        val variant = this
        val flavorName = variant.flavorName // 格式: dimensionAChannelHuawei
        val buildType = variant.buildType.name
        val version = variant.versionName.replace(".", "_") // 替换版本号中的点

        // 动态获取当前渠道的应用名称
        val currentAppName = try {
            val lowerFlavor = flavorName.lowercase()
            val channelTriple = (channelJson as Map<*, *>)[lowerFlavor].asChannelTriple()
            val channelIncludedByEnv = isChannelIncludedByEnv(lowerFlavor, envAppChannelRaw)
            when {
                envAppName != null && channelIncludedByEnv -> envAppName
                channelTriple.appName != null -> channelTriple.appName
                else -> defaultAppName
            }
        } catch (e: Exception) {
            defaultAppName
        }

        // 处理 APK 输出
        variant.outputs.all {
            val output = this as BaseVariantOutputImpl
            val apkName =
                "${currentAppName}_${flavorName}_${buildType}_apk_${buildTime}_v${version}_${versionCode}.apk"
            output.outputFileName = apkName
        }
        // 处理 App Bundle 输出（推荐用下面方式）
        tasks.matching { it.name == "bundle${flavorName.capitalize()}${buildType.capitalize()}" }
            .configureEach {
                doLast {
                    val bundleDir =
                        "${buildDir}/outputs/bundle/${flavorName}${buildType.capitalize()}/"
                    val bundleFiles = file(bundleDir).listFiles { _, name -> name.endsWith(".aab") }
                    bundleFiles?.forEach { file ->
                        val bundleName =
                            "${currentAppName}_${flavorName}_${buildType}_bundle_${buildTime}_v$version.aab"
                        file.renameTo(File(file.parent, bundleName))
                    }
                }
            }
    }
}



androidComponents {
    onVariants { variant ->
        val flavor = variant.flavorName?.lowercase()
        val channelIncludedByEnv = when {
            envAppChannelRaw.isNullOrBlank() -> false
            envAppChannelRaw == "nondevapks" -> flavor != "dev"
            else -> envAppChannelRaw.split(',', ';').map { it.trim() }.any { it == flavor }
        }
        val channelTriple = (channelJson as Map<*, *>)[flavor].asChannelTriple()
        val persistedVersionName = channelTriple.versionName
        val persistedVersionCode = channelTriple.versionCode

        val finalVersionName = when {
            channelIncludedByEnv && envVersionName != null -> envVersionName
            persistedVersionName != null -> persistedVersionName
            else -> variant.outputs.first().versionName.get()
        }
        val finalVersionCode = when {
            channelIncludedByEnv && envVersionCode != null -> envVersionCode
            persistedVersionCode != null -> persistedVersionCode
            else -> variant.outputs.first().versionCode.get()
        }
        variant.outputs.forEach {
            it.versionName.set(finalVersionName)
            it.versionCode.set(finalVersionCode)
        }
    }
}
fun isChannelIncludedByEnv(flavorName: String, envAppChannelRaw: String?): Boolean {
    if (envAppChannelRaw.isNullOrBlank()) {
        return false
    }
    val lowerFlavor = flavorName.lowercase()
    return if (envAppChannelRaw == "nondevapks") {
        lowerFlavor != "dev"
    } else {
        envAppChannelRaw.split(',', ';').map { it.trim().lowercase() }.any { it == lowerFlavor }
    }
}


// 签名管理相关函数
fun getRemoteSigningConfig(signingIdentifier: String): Map<String, String> {
    val SIGNING_PROPERTIES_PATH = "/home/x/pub/global-signing-config.properties"
    println("start------")
    try {
        val propertiesFile = File(SIGNING_PROPERTIES_PATH)
        if (!propertiesFile.exists()) {
            throw GradleException("远程签名配置文件不存在")
        }

        val properties = Properties()
        propertiesFile.reader(Charsets.UTF_8).use { properties.load(it) }

        val folderPath = properties.getProperty(signingIdentifier)
        if (folderPath.isNullOrBlank()) {
            throw GradleException("未找到签名标识 '$signingIdentifier' 对应的文件夹路径")
        }

        val folder = File(folderPath)
        if (!folder.exists() || !folder.isDirectory) {
            throw GradleException("签名文件夹不存在: $folderPath")
        }

        // 查找jks文件
        val jksFiles = folder.listFiles { file ->
            file.isFile && file.name.endsWith(".jks", ignoreCase = true)
        } ?: emptyArray()

        if (jksFiles.isEmpty()) {
            throw GradleException("在文件夹 $folderPath 中未找到jks文件")
        }

        val jksFile = jksFiles[0]
        println("📁 找到jks文件: ${jksFile.name} ")

        // 查找txt文件
        val txtFiles = folder.listFiles { file ->
            file.isFile && file.name.endsWith(".txt", ignoreCase = true)
        } ?: emptyArray()

        if (txtFiles.isEmpty()) {
            throw GradleException("在文件夹 $folderPath 中未找到txt文件")
        }

        val txtFile = txtFiles[0]
        val lines = txtFile.readLines().map { it.trim() }.filter { it.isNotBlank() }

        if (lines.size < 2) {
            throw GradleException("txt文件内容格式错误")
        }

        val keyAlias = lines[0]
        val keyPassword = lines[1]
        // 假设storePassword和keyPassword相同
        val storePassword = if (lines.size >= 3) lines[2] else keyPassword
        println("keyAlias $keyAlias")
        return mapOf(
            "signingStoreFile" to jksFile.absolutePath,
            "signingStorePassword" to storePassword,
            "signingKeyAlias" to keyAlias,
            "signingKeyPassword" to keyPassword
        )
    } catch (e: Exception) {
        throw GradleException(" 获取签名配置失败 ($signingIdentifier): ${e.message}")
    }
}

fun windows(): Boolean {
    val osName = System.getProperty("os.name").lowercase()
    println(osName)
    return "windows" in osName
}

fun email(): String {
    return when (defaultCompanyMain) {
        "jzyh" -> "jieziyinhua@163.com"
        "gqzl" -> "guangqizhilian@163.com"
        "fywh" -> "hefeifenyiwenhua@163.com"
        "zhwx" -> "hefeizhihuikeji@163.com"
        "smzt" -> "senmengzhitou@163.com"
        "sdkj" -> "hefeishangdongkeji@163.com"
        "xykj" -> "hubeixingyaokeji@163.com"
        "hzyyg" -> "yingyuegekeji@163.com"
        "hfcmmw" -> "chengmengwuxian@163.com"
        "hfczc" -> "chizichengkeji@163.com"
        "hbgyy" -> "guangyiyunkeji@163.com"
        "ncsf" -> "nanchangsangkui@163.com"
        "njxr" -> "nanjingxuran@163.com"
        "shsyy" -> "shuyiyunkeji@163.com"
        //  星遥第一分公司
        else -> "hubeixingyaokeji01@163.com"
    }
}

dependencies {
    implementation("com.dream:commonlib:2.1.0")
    implementation("com.adlib:gromore:3.0.2")
    implementation("com.dream:login-pay:1.0.20")
    implementation("com.arthenica:mobile-ffmpeg-min:4.4.LTS")
    implementation("com.makeramen:roundedimageview:2.3.0")
    implementation("io.supercharge:shimmerlayout:2.1.0")
    implementation("com.amap.api:3dmap-location-search:latest.integration")
    implementation("com.sena:advanced_popup:1.0.6")
//    ksp("androidx.room:room-compiler:2.7.2")//根据需要解开注释
}
