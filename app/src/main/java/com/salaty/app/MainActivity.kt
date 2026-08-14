package com.salaty.app

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var locationManager: LocationManager
    private lateinit var sensorManager: SensorManager
    private var rotationSensor: Sensor? = null
    private var qiblaBearing = 0.0
    private var qiblaText: TextView? = null

    private val azkar = listOf(
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
        "الْحَمْدُ لِلَّهِ",
        "اللَّهُ أَكْبَرُ",
        "لَا إِلَهَ إِلَّا اللَّهُ",
        "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ",
        "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        locationManager = getSystemService(LOCATION_SERVICE) as LocationManager
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        PrayerNotification.createChannel(this)
        showHome(null)
    }

    override fun onResume() {
        super.onResume()
        rotationSensor?.let { sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (qiblaText == null || event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        val matrix = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        val orientation = FloatArray(3)
        SensorManager.getOrientation(matrix, orientation)
        var azimuth = Math.toDegrees(orientation[0].toDouble()).toFloat()
        if (azimuth < 0) azimuth += 360f
        var relative = qiblaBearing - azimuth
        while (relative < 0) relative += 360.0
        while (relative >= 360) relative -= 360.0
        qiblaText?.text = "🕋 اتجاه القبلة\n${relative.roundToInt()}°\n\nحرّك الهاتف ببطء لمعايرة الاتجاه"
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun base() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(22, 28, 22, 22)
        setBackgroundColor(ContextCompat.getColor(this@MainActivity, com.salaty.app.R.color.background))
        layoutParams = LinearLayout.LayoutParams(-1, -1)
        textDirection = LinearLayout.TEXT_DIRECTION_RTL
    }

    private fun title(text: String, size: Float = 28f) = TextView(this).apply {
        this.text = text
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_main))
        setPadding(8, 8, 8, 14)
    }

    private fun button(text: String, action: () -> Unit) =
        com.google.android.material.button.MaterialButton(this).apply {
            this.text = text
            textSize = 16f
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(-1, 58).apply { setMargins(0, 7, 0, 7) }
        }

    private fun requestLocation(onResult: (Location?) -> Unit) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 100)
            Toast.makeText(this, "اسمح بالموقع لحساب المواقيت والقبلة", Toast.LENGTH_LONG).show()
            onResult(null)
            return
        }
        var best: Location? = null
        listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).forEach { provider ->
            try {
                val l = locationManager.getLastKnownLocation(provider)
                if (l != null && (best == null || l.accuracy < best!!.accuracy)) best = l
            } catch (_: SecurityException) {}
        }
        onResult(best)
    }

    private fun tz() = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 3600000.0

    private fun showHome(location: Location?) {
        val root = base()
        root.addView(title("🕌 صلاتي | SALATY", 30f))
        root.addView(title("صلاتك وذكرك معاك كل يوم", 17f))
        root.addView(title(SimpleDateFormat("EEEE، d MMMM yyyy", Locale("ar")).format(Date()), 15f))

        if (location == null) {
            root.addView(title("ابدأ بتحديد موقعك", 20f))
            root.addView(button("📍 تحديد موقعي وحساب المواقيت") { requestLocation { showHome(it) } })
        } else {
            val prayers = PrayerTimes.calculate(location.latitude, location.longitude, tz())
            val now = Calendar.getInstance()
            val current = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val next = prayers.firstOrNull { it.hour * 60 + it.minute > current } ?: prayers.first()
            root.addView(title("الصلاة القادمة\n${next.name}\n%02d:%02d".format(next.hour, next.minute), 22f))
            root.addView(title(prayers.joinToString("\n") {
                "${it.name}    %02d:%02d".format(it.hour, it.minute)
            }, 18f))
            root.addView(button("🔔 تفعيل تنبيهات اليوم") {
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
                }
                prayers.forEach { PrayerNotification.schedule(this, it) }
                Toast.makeText(this, "تم جدولة التنبيهات", Toast.LENGTH_LONG).show()
            })
        }

        root.addView(button("📿 الأذكار") { showAzkar() })
        root.addView(button("❤️ المفضلة") { showFavorites() })
        root.addView(button("📿 المسبحة") { showTasbih() })
        root.addView(button("🧭 القبلة") { showQibla() })
        root.addView(button("💎 النسخة المميزة") { showPremium() })
        root.addView(button("⚙️ الإعدادات") { showSettings() })
        setContentView(root)
    }

    private fun showAzkar() {
        val root = base()
        root.addView(title("📿 الأذكار"))
        val fav = LocalStore.getFavorites(this)
        azkar.forEachIndexed { i, z ->
            root.addView(button("${i + 1}. $z\n${if (fav.contains(z)) "♥ محفوظ" else "♡ حفظ"}") {
                LocalStore.toggleFavorite(this, z)
                showAzkar()
            })
        }
        root.addView(button("← الرئيسية") { showHome(null) })
        setContentView(root)
    }

    private fun showFavorites() {
        val root = base()
        root.addView(title("❤️ المفضلة"))
        val fav = LocalStore.getFavorites(this)
        if (fav.isEmpty()) root.addView(title("لا توجد أذكار محفوظة", 18f))
        fav.forEach { z ->
            root.addView(button("♥ $z") {
                LocalStore.toggleFavorite(this, z)
                showFavorites()
            })
        }
        root.addView(button("← الرئيسية") { showHome(null) })
        setContentView(root)
    }

    private fun showTasbih() {
        val root = base()
        root.addView(title("📿 المسبحة"))
        val count = TextView(this).apply {
            text = LocalStore.getTasbih(this@MainActivity).toString()
            textSize = 56f
            gravity = Gravity.CENTER
            setPadding(8, 30, 8, 30)
        }
        root.addView(count)
        var n = LocalStore.getTasbih(this)
        root.addView(button("سبحان الله — اضغط للتسبيح") { n++; LocalStore.setTasbih(this,n); count.text=n.toString() })
        root.addView(button("تصفير العداد") { n=0; LocalStore.setTasbih(this,0); count.text="0" })
        root.addView(button("← الرئيسية") { showHome(null) })
        setContentView(root)
    }

    private fun showQibla() {
        val root = base()
        root.addView(title("🧭 القبلة"))
        qiblaText = TextView(this).apply { text="جارٍ تحديد الموقع..."; textSize=22f; gravity=Gravity.CENTER; setPadding(10,30,10,30) }
        root.addView(qiblaText)
        root.addView(button("📍 تحديث الموقع") {
            requestLocation { loc ->
                if (loc != null) {
                    qiblaBearing = Qibla.bearingFrom(loc.latitude, loc.longitude)
                    qiblaText?.text="🕋 اتجاه القبلة ${qiblaBearing.roundToInt()}°\nحرّك الهاتف ببطء"
                }
            }
        })
        root.addView(button("← الرئيسية") { qiblaText=null; showHome(null) })
        setContentView(root)
        requestLocation { loc ->
            if (loc != null) {
                qiblaBearing=Qibla.bearingFrom(loc.latitude,loc.longitude)
                qiblaText?.text="🕋 اتجاه القبلة ${qiblaBearing.roundToInt()}°\nحرّك الهاتف ببطء"
            } else qiblaText?.text="اسمح بالموقع أولًا"
        }
    }

    private fun showPremium() {
        val root = base()
        root.addView(title("💎 صلاتي Premium", 28f))
        root.addView(title(
            if (SubscriptionStore.isPremium(this))
                "أنت تستخدم النسخة المميزة"
            else
                "نسخة بدون إعلانات + مزايا إضافية",
            18f
        ))
        if (!SubscriptionStore.isPremium(this)) {
            root.addView(button("تجربة Premium في نسخة التطوير") {
                SubscriptionStore.setPremiumForDevelopment(this, true)
                Toast.makeText(this, "تم تفعيل Premium للتجربة", Toast.LENGTH_SHORT).show()
                showPremium()
            })
        } else {
            root.addView(button("إيقاف Premium التجريبي") {
                SubscriptionStore.setPremiumForDevelopment(this, false)
                showPremium()
            })
        }
        root.addView(title("ملاحظة: الشراء الحقيقي يحتاج ربط Google Play Billing قبل النشر.", 14f))
        root.addView(button("← الرئيسية") { showHome(null) })
        setContentView(root)
    }

    private fun showSettings() {
        val root = base()
        root.addView(title("⚙️ الإعدادات"))
        root.addView(title("الإصدار 5.0 — صلاتي", 18f))
        root.addView(button("🔔 إعداد الإشعارات") {
            if (Build.VERSION.SDK_INT >= 33) ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            else Toast.makeText(this, "الإشعارات متاحة", Toast.LENGTH_SHORT).show()
        })
        root.addView(button("← الرئيسية") { showHome(null) })
        setContentView(root)
    }
}
