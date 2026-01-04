# 项目介绍

本项目为通用 Android 脚手架工程，旨在帮助开发者快速搭建项目基础框架，实现逻辑统一、依赖同步，提升后续开发与维护效率。

---

## 脚手架初始化流程

1. **重命名项目**
   - 下载本项目后，将项目根目录重命名为你要开发的项目英文名,并发给billy。
   - 同时修改 `settings.gradle.kts` 文件中的 `rootProject.name`，保持与根目录名称一致。

2. **配置包名与应用名**
   - 修改 `app/build.gradle.kts` 文件中的 `namespace` 和 `applicationId`，以及 `src/main/java` 目录下的包名，三者需保持一致。
   - 包名由产品分配(后台查看配置)。
   - 修改 `val defaultAppName by extra { "万能遥控器" }` 为你的 App 名称(不做强制要求,但为了你运行在手机上有所区分,建议命名 项目名称_马甲)。

3. **替换 Manifest 占位属性**
   - 在 `app/build.gradle.kts` 文件中，将 `manifestPlaceholders` 预留的属性值全部替换为产品提供的实际值,AD_FULL_SCREEN使用热启开屏,AD_HALF_SCREEN使用子页面插屏。

4. **更新依赖版本**
   - 在 `app/build.gradle.kts` 文件中，将依赖项更新为最新版本,详见群消息。如不确定，请联系 Billy 获取帮助。(不做要求,除非要使用库提供的新功能)

5. **配置 Git 仓库地址**
   - 将当前项目的 Git 地址更换为 Billy 分配的新仓库地址。

6. **代码说明**
   - 脚手架中的部分代码仅用于演示，并非真实接口。
   - 项目内已集成底部导航模块，可按需取用。
   - 脚手架代码可全部删除，但建议先熟悉，App/SplashActivity代码为通用实现,可以改名但不要删除代码。
7. **开发前阅读 开发注意点.md **
---

## 联系方式

如有疑问或需协助，请联系产品或 Billy。

