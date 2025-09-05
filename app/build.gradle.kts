import com.android.build.gradle.internal.api.BaseVariantOutputImpl
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.gradle.api.tasks.bundling.Zip

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.room)
    id("com.google.devtools.ksp") version "2.2.0-2.0.2"
}
// 根项目下定义全局时间戳（避免每个变体重复生成）
val buildTime by extra { SimpleDateFormat("yyyyMMdd_HHmm").format(Date()) }
// 定义应用名称
val appName by extra { "万能遥控器" }
android {
    namespace = "com.dream.scaffold"
    compileSdk = 34
//    packaging {
//        jniLibs {
//            excludes += setOf("**/libAMapSDK_MAP_v10_1_300.so") 引入navigation-amap-all库,如果没用到地图解开这里,打包排除这个so库
//        }
//    }
    defaultConfig {
        applicationId = "com.dream.scaffold"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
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
        manifestPlaceholders["AD_APP_NAME"] = "遥控器0"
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
            isJniDebuggable=false
            isShrinkResources=true
            isDebuggable=false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("releaseConfig")
            resValue("bool", "is_debug", "false")
        }
        // 调试版本
        debug {
            isMinifyEnabled=false
            isDebuggable=true
            isJniDebuggable=true
            signingConfig = signingConfigs.getByName("releaseConfig")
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
        viewBinding=true
        dataBinding=false
    }
    // 多渠道打包配置，给清单文件传递渠道参数
    flavorDimensions += "channel"
    productFlavors {
        create("dev") {
            dimension = "channel"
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
            val apkName = "${appName}_${flavorName}_${buildType}_apk_${buildTime}_v${version}_${versionCode}.apk"
            output.outputFileName = apkName
        }
        // 处理 App Bundle 输出（推荐用下面方式）
        tasks.matching { it.name == "bundle${flavorName.capitalize()}${buildType.capitalize()}" }.configureEach {
            doLast {
                val bundleDir = "${buildDir}/outputs/bundle/${flavorName}${buildType.capitalize()}/"
                val bundleFiles = file(bundleDir).listFiles { _, name -> name.endsWith(".aab") }
                bundleFiles?.forEach { file ->
                    val bundleName = "${appName}_${flavorName}_${buildType}_bundle_${buildTime}_v$version.aab"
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

val excludedFlavor = "dev"
val nonDevFlavorNames = android.productFlavors.names.filter { it != excludedFlavor }

tasks.register<Copy>("releaseNonDevApks") {
    group = "package_config"
    description = "对dev渠道以外进行打包并将apk移动到一个目录下并压缩"
// 拷贝输出 APK 到统一目录
    val outputDir = File(rootProject.projectDir, "release-apks")
    if(outputDir.exists()){
        outputDir.deleteRecursively()
    }
    val file=rootProject.projectDir.listFiles()!!.find { it.absolutePath.contains("release-apks")&&it.name.contains(".zip") }
    file?.delete()
    val assembleTasks = nonDevFlavorNames.map { flavor ->
        "assemble${flavor.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }}Release"
    }
    dependsOn(assembleTasks)


    into(outputDir)

    nonDevFlavorNames.forEach { flavor ->
        from(File(buildDir, "outputs/apk/${flavor}/release")) {
            include("*.apk")
        }
    }

    doFirst {
        outputDir.mkdirs()
    }

    // 完成后自动压缩 release-apks 目录
    finalizedBy("zipReleaseApks")
}

// 压缩 release-apks 目录
tasks.register<Zip>("zipReleaseApks") {
    group = "package_config"
    description = "压缩apks到zip"
    from(File(rootProject.projectDir, "release-apks"))
    destinationDirectory.set(rootProject.layout.projectDirectory.asFile)
    archiveFileName.set("release-apks-${buildTime}.zip")
}

dependencies {
    implementation("com.dream:commonlib:1.0.1.57")
    ksp("androidx.room:room-compiler:2.7.2")
}