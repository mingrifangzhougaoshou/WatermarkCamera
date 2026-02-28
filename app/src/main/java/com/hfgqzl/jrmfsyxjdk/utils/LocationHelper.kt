package com.hfgqzl.jrmfsyxjdk.utils

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.amap.api.location.AMapLocation
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.dream.baselib.utils.GsonTools
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.abs

class LocationHelper(private val context: Context) {

    companion object {
        private const val TAG = "LocationHelper"

        @Volatile
        private var instance: LocationHelper? = null

        fun getInstance(context: Context): LocationHelper {
            return instance ?: synchronized(this) {
                instance ?: LocationHelper(context.applicationContext).also { instance = it }
            }
        }

        /**
         * 统一的地点文案生成规则
         */
        fun formatLocationAddress(info: LocationInfo?): String {
            if (info == null) {
                return ""
            }
            val savedAddress = info.address?.trim().orEmpty()
            if (savedAddress.isNotEmpty() && info.provider == "manual") {
                return savedAddress
            }
            val cityPart = info.city ?: ""
            val districtPart = info.district ?: ""
            val streetPart = info.street ?: ""
            val streetNumPart = info.streetNumber ?: ""
            val builder = StringBuilder()
            if (cityPart.isNotEmpty()) {
                builder.append(cityPart)
            }
            if (districtPart.isNotEmpty()) {
                builder.append(districtPart)
            }
            if (streetPart.isNotEmpty()) {
                builder.append(streetPart)
            }
            if (streetNumPart.isNotEmpty()) {
                builder.append(streetNumPart)
            }
            var addressText = builder.toString()
            if (addressText.isEmpty()) {
                addressText = if (savedAddress.isNotEmpty()) {
                    savedAddress
                } else {
                    "纬度:${info.latitude}, 经度:${info.longitude}"
                }
            }
            return addressText
        }

        @Volatile
        private var cachedElevationItems: List<CityElevationItem>? = null

        fun formatLatLngText(latitude: Double, longitude: Double): String {
            val latText = String.format(Locale.getDefault(), "%.6f", latitude)
            val lngText = String.format(Locale.getDefault(), "%.6f", longitude)
            return "$latText、$lngText"
        }

        fun lookupElevationFromLocalJson(context: Context, info: LocationInfo): Double? {
            val items = loadElevationItems(context)
            if (items.isEmpty()) {
                Log.e(TAG, "lookupElevationFromLocalJson empty items")
                return null
            }

            val candidates = listOfNotNull(info.city, info.district, info.province)
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            for (raw in candidates) {
                val key = normalizeCityName(raw)
                val match = items.firstOrNull { normalizeCityName(it.city) == key }
                if (match != null) {
                    Log.d(
                        TAG,
                        "lookupElevationFromLocalJson match by name raw=$raw key=$key elevation=${match.elevation}"
                    )
                    return match.elevation
                }
            }

            val lat = info.latitude
            val lng = info.longitude
            if (lat == 0.0 && lng == 0.0) {
                Log.d(TAG, "lookupElevationFromLocalJson skip nearest due to 0,0 coords")
                return null
            }

            var best: CityElevationItem? = null
            var bestScore = Double.MAX_VALUE
            for (item in items) {
                val dLat = lat - item.latitude
                val dLng = lng - item.longitude
                val score = dLat * dLat + dLng * dLng
                if (score < bestScore) {
                    bestScore = score
                    best = item
                }
            }

            val nearest = best ?: return null
            val maxDelta = 1.5
            val accept =
                abs(lat - nearest.latitude) <= maxDelta && abs(lng - nearest.longitude) <= maxDelta
            if (!accept) {
                Log.d(
                    TAG,
                    "lookupElevationFromLocalJson nearest too far city=${nearest.city} " +
                            "loc=($lat,$lng) nearest=(${nearest.latitude},${nearest.longitude}) score=$bestScore"
                )
                return null
            }

            Log.d(
                TAG,
                "lookupElevationFromLocalJson match by nearest city=${nearest.city} elevation=${nearest.elevation} " +
                        "loc=($lat,$lng) nearest=(${nearest.latitude},${nearest.longitude}) score=$bestScore"
            )
            return nearest.elevation
        }

        private fun loadElevationItems(context: Context): List<CityElevationItem> {
            val cached = cachedElevationItems
            if (cached != null) return cached

            return try {
                val json = context.assets.open("city_elevation.json").use { input ->
                    BufferedReader(InputStreamReader(input)).use { it.readText() }
                }
                val array = GsonTools.fromJson(json, Array<CityElevationItem>::class.java)
                val list = array?.toList().orEmpty()
                cachedElevationItems = list
                Log.d(TAG, "loadElevationItems success size=${list.size}")
                list
            } catch (e: Exception) {
                Log.e(TAG, "loadElevationItems exception=${e.message}")
                e.printStackTrace()
                emptyList()
            }
        }

        private fun normalizeCityName(name: String?): String {
            val raw = name?.trim().orEmpty()
            if (raw.isEmpty()) return ""

            var s = raw
            val suffixes = arrayOf(
                "市",
                "地区",
                "盟",
                "自治州",
                "自治县",
                "自治旗",
                "旗",
                "县",
                "区"
            )
            var changed = true
            while (changed) {
                changed = false
                for (suffix in suffixes) {
                    if (s.endsWith(suffix) && s.length > suffix.length) {
                        s = s.removeSuffix(suffix).trim()
                        changed = true
                    }
                }
            }
            return s
        }
    }

    private var locationClient: AMapLocationClient? = null
    private var locationOption: AMapLocationClientOption? = null

    /**
     * 高德定位基础信息数据模型（包含经纬度、行政区划、地址与海拔等）
     */
    @Keep
    data class LocationInfo(
        val latitude: Double,
        val longitude: Double,
        val country: String?,
        val province: String?,
        val city: String?,
        val district: String?,
        val street: String?,
        val streetNumber: String?,
        val address: String?,
        val cityCode: String?,
        val adCode: String?,
        var altitude: Double,
        val accuracy: Float,
        val provider: String?,
        val time: Long
    )

    @Keep
    data class CityElevationItem(
        val city: String?,
        val longitude: Double,
        val latitude: Double,
        val elevation: Double
    )

    /**
     * 单次定位
     */
    fun startSingleLocation(callback: (AMapLocation?) -> Unit) {
        stopLocation()

        locationClient = AMapLocationClient(context.applicationContext)

        locationOption = AMapLocationClientOption().apply {
            // 使用设备传感器模式，尝试获取海拔
//            locationMode = AMapLocationClientOption.AMapLocationMode.Device_Sensors

            // 或者使用混合模式
             locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy

            isOnceLocation = true
            isNeedAddress = true
            httpTimeOut = 30000
            isLocationCacheEnable = false

            // 尝试启用GPS优先
            isGpsFirst = true

            // 设置定位间隔（毫秒）
            interval = 2000

            // 启用传感器（海拔需要）
            isSensorEnable = true
        }

        // 高德SDK可能需要设置自定义位置源来获取海拔
        try {
            val clazz = Class.forName("com.amap.api.location.AMapLocationClientOption")
            val method = clazz.getMethod("setLocationPurpose", Class.forName("com.amap.api.location.AMapLocationClientOption\$AMapLocationPurpose"))
            val purposeEnum = Class.forName("com.amap.api.location.AMapLocationClientOption\$AMapLocationPurpose")
                .getDeclaredField("SignIn").get(null)
            method.invoke(locationOption, purposeEnum)
        } catch (e: Exception) {
            Log.w(TAG, "无法设置定位目的: ${e.message}")
        }

        locationClient?.setLocationListener { location ->
            if (location != null && location.errorCode == 0) {
                // 检查是否有海拔信息
                val hasAltitude = location.hasAltitude()
                val altitude = location.altitude
                Log.d(
                    TAG,
                    "定位成功: lat=${location.latitude}, lon=${location.longitude}, " +
                            "altitude=$altitude, hasAltitude=$hasAltitude, " +
                            "addr=${location.address}, provider=${location.provider}"
                )

                callback(location)
            } else {
                Log.e(TAG, "定位失败: errorCode=${location?.errorCode}, errorInfo=${location?.errorInfo}")
                callback(null)
            }
            stopLocation()
        }

        locationClient?.setLocationOption(locationOption)
        locationClient?.startLocation()
    }

    /**
     * 单次定位并返回整理后的基础信息（含海拔）
     */
    fun startSingleLocationInfo(callback: (LocationInfo?) -> Unit) {
        startSingleLocation { location ->
            if (location == null) {
                Log.e(TAG, "startSingleLocationInfo 定位结果为空")
                callback(null)
                return@startSingleLocation
            }
            val info = LocationInfo(
                latitude = location.latitude,
                longitude = location.longitude,
                country = location.country,
                province = location.province,
                city = location.city,
                district = location.district,
                street = location.street,
                streetNumber = location.streetNum,
                address = location.address,
                cityCode = location.cityCode,
                adCode = location.adCode,
                altitude = location.altitude,
                accuracy = location.accuracy,
                provider = location.provider,
                time = location.time
            )
            Log.d(
                TAG,
                "组装定位信息: lat=${info.latitude}, lon=${info.longitude}, altitude=${info.altitude}, addr=${info.address}"
            )
            callback(info)
        }
    }

    fun stopLocation() {
        if (locationClient != null) {
            Log.d(TAG, "stopLocation 停止并销毁定位客户端")
            locationClient?.stopLocation()
            locationClient?.onDestroy()
            locationClient = null
        }
        locationOption = null
    }

    fun destroy() {
        Log.d(TAG, "destroy 释放定位相关资源")
        locationClient?.stopLocation()
        locationClient?.onDestroy()
        locationClient = null
        locationOption = null
    }

}
