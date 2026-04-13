---
name: vip-member-module
description: 维护和排查 Android 会员模块与支付流程（微信/支付宝）。在出现“支付失败、支付成功后未进入会员、会员状态刷新延迟、永久会员支付异常”等问题时使用。适用于梳理会员功能、核对支付参数、解读日志、执行最小改动修复。
---

# 会员模块技能

## 功能范围

- 展示会员套餐（月/年/永久）与倒计时优惠信息
- 切换支付方式（微信/支付宝）
- 发起支付并处理 `PayResult.Success/Failed/Cancel`
- 支付后刷新会员信息并驱动页面状态更新
- 会员状态统一判定（有效会员/永久会员）

## 关键代码入口

- `app/src/main/java/com/hzyyg/syxjzddk/splash/vip/VipShowActivity.kt`
  - 套餐与支付主流程
  - 支付参数构造与日志
  - 支付回调与恢复逻辑
- `app/src/main/java/com/hzyyg/syxjzddk/utils/VipHelper.kt`
  - `isValidVip()` / `isPerpetualVip()` 判定逻辑
- `app/src/main/java/com/dream/scaffold/splash/ui/MineTabFragment.kt`
- `app/src/main/java/com/hzyyg/syxjzddk/splash/MineActivity.kt`
  - 会员态 UI 消费方（验证会员状态是否生效）

## 支付参数规则

- 保持最小参数集，不传 `type`（历史约束）
- `AccountManager.pay(...)` 使用参数：
  - `payType`
  - `id`
  - `price`
  - `reducedSwitch`
  - `name`
  - `isOneTimePayment`
- `isOneTimePayment` 判定基于后端字段：
  - `memberType == "0"` 或 `renewalType == "0"` 或 `groupId == "0"` 才视为一次性
- 支付宝通道兼容策略：
  - 实际下发参数 `payOneTime = false`（仅 ALIPAY 生效）
  - 目的：避免永久会员在支付宝通道按 one-time 模型被服务端拦截

## 标准排障流程

1. 收集一条完整失败日志
   - 关键字段：`type/goodsId/price/reducedSwitch/goodsType/memberType/renewalType/groupId/goodsName/oneTimePayment/payOneTime/message`
2. 校验商品信息有效性
   - `goodsId > 0`
   - `price > 0`
   - 名称和后端类型字段不为空
3. 校验参数模型是否与通道匹配
   - 支付宝失败优先看 `payOneTime` 是否被错误置为 `true`
   - 永久套餐看后端字段是否真的为 `"0"` 类型
4. 校验“失败回调后恢复”链路
   - `tryRecoverVipStateAfterExternalPay(...)` 是否触发
   - 轮询恢复期间是否刷新会员状态
5. 校验会员状态刷新链路
   - `refreshMemberStateAfterPay()` 是否执行
   - 是否调用 `vipGoodsInfo()` 与 `ApiManager.userInfo()`
   - `PreferenceManager.saveUserInfo(...)` 是否成功
6. 校验会员判定结果
   - `VipHelper.isValidVip()` / `isPerpetualVip()` 日志是否为 `true`

## 常见问题与对应修复

- 现象：支付宝购买永久会员提示支付失败
  - 修复：支付宝通道 `payOneTime=false`；仅按后端字段判定 one-time
- 现象：回调失败但用户实际已支付
  - 修复：失败/取消分支启动恢复轮询，轮询中刷新会员状态并二次判定
- 现象：支付成功后仍非会员态
  - 修复：支付后强制刷新用户信息并落库，再由 `VipHelper` 判定
- 现象：仅某个套餐失败
  - 修复：比对该套餐 `memberType/renewalType/groupId/reducedSwitch/price` 与可支付套餐差异

## 调试日志建议

- 保留以下两条日志：
  - 发起支付日志：完整打印参数（含 `payOneTime`）
  - 失败日志：完整打印失败时参数和 `message`
- 恢复链路日志必须包含：
  - `source`
  - `attempt`
  - `isVip`

## 验证命令

```powershell
$env:JAVA_HOME='C:\Users\win\.jdks\ms-17.0.18'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; .\gradlew.bat :app:compileDevDebugKotlin -x lint
```

## 修改原则

- 优先最小改动，不影响其他支付通道
- 支付参数修改先加日志再改逻辑
- 不回退用户已要求保留的行为约束（例如不传 `type`）
