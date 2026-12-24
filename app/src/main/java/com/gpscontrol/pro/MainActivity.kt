package com.gpscontrol.pro

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.*

class MainActivity : Activity(), LocationListener {
    private lateinit var lm: LocationManager
    private lateinit var root: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var locationText: TextView
    private lateinit var accuracyText: TextView
    private lateinit var satelliteText: TextView
    private lateinit var geofenceText: TextView
    private lateinit var historyText: TextView
    private val prefs by lazy { getSharedPreferences("gps_control", Context.MODE_PRIVATE) }
    private val history = mutableListOf<String>()
    private var lastLocation: Location? = null
    private var satellitesVisible = 0
    private var satellitesUsed = 0
    private var intervalMs = 3000L
    private var centerLat = -8.5833
    private var centerLon = 116.1167
    private var radiusM = 100.0
    private var running = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
        centerLat = prefs.getString("center_lat", "-8.5833")?.toDoubleOrNull() ?: -8.5833
        centerLon = prefs.getString("center_lon", "116.1167")?.toDoubleOrNull() ?: 116.1167
        radiusM = prefs.getString("radius", "100")?.toDoubleOrNull() ?: 100.0
        intervalMs = prefs.getLong("interval", 3000L)
        history.addAll(prefs.getStringSet("history", emptySet())?.toList()?.sortedDescending() ?: emptyList())
        buildUi()
        updateUi()
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 24)
            setBackgroundColor(0xFF071426.toInt())
        }
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(body)
        root.addView(scroll)
        setContentView(root)

        body.addView(text("GPS CONTROL CENTER PRO", 24, 0xFFFFD783.toInt(), true))
        body.addView(text("ULTIMATE v2 • Android GPS diagnostics", 13, 0xFFB9C6D8.toInt()))
        body.addView(card("GPS MONITOR PRO") { 
            statusText = text("Status: menunggu izin lokasi", 15, 0xFFFFFFFF.toInt())
            locationText = text("Koordinat: —", 14, 0xFFFFFFFF.toInt())
            accuracyText = text("Akurasi: —", 14, 0xFFFFFFFF.toInt())
            addView(statusText); addView(locationText); addView(accuracyText)
            addView(button("MULAI PEMANTAUAN GPS") { startGps() })
            addView(button("HENTIKAN PEMANTAUAN") { stopGps() })
            addView(button("BUKA PENGATURAN LOKASI ANDROID") {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            })
        })
        body.addView(card("SATELLITE ANALYZER") {
            satelliteText = text("Satelit terlihat: — | digunakan: —", 14, 0xFFFFFFFF.toInt())
            addView(satelliteText)
        })
        body.addView(card("ACCURACY ANALYZER & GPS INTELLIGENCE") {
            addView(text("Kualitas adalah indikasi berdasarkan nilai akurasi horizontal perangkat.", 13, 0xFFB9C6D8.toInt()))
        })
        body.addView(card("GEOFENCE MANAGER") {
            geofenceText = text("Status area: belum ada sampel", 14, 0xFFFFFFFF.toInt())
            addView(geofenceText)
            val lat = EditText(this@MainActivity).apply { hint = "Latitude titik pusat"; setSingleLine(); setText(centerLat.toString()) }
            val lon = EditText(this@MainActivity).apply { hint = "Longitude titik pusat"; setSingleLine(); setText(centerLon.toString()) }
            val rad = EditText(this@MainActivity).apply { hint = "Radius meter"; setSingleLine(); setText(radiusM.toString()); inputType = 8194 }
            addView(lat); addView(lon); addView(rad)
            addView(button("SIMPAN TITIK & RADIUS") {
                val a = lat.text.toString().toDoubleOrNull()
                val b = lon.text.toString().toDoubleOrNull()
                val c = rad.text.toString().toDoubleOrNull()
                if (a == null || b == null || c == null || a !in -90.0..90.0 || b !in -180.0..180.0 || c <= 0) {
                    toast("Koordinat atau radius tidak valid")
                } else {
                    centerLat = a; centerLon = b; radiusM = c
                    prefs.edit().putString("center_lat", "$a").putString("center_lon", "$b").putString("radius", "$c").apply()
                    updateUi()
                    toast("Titik geofence disimpan di perangkat")
                }
            })
        })
        body.addView(card("LOCATION HISTORY & REPORT CENTER") {
            historyText = text("Belum ada riwayat", 13, 0xFFFFFFFF.toInt())
            addView(historyText)
            addView(button("EKSPOR RIWAYAT CSV") { exportCsv() })
            addView(button("EKSPOR RIWAYAT JSON") { exportJson() })
            addView(button("HAPUS RIWAYAT") {
                history.clear(); persistHistory(); updateUi(); toast("Riwayat lokal dihapus")
            })
        })
        body.addView(card("SYSTEM CONTROL & PRIVACY") {
            addView(text("Data lokasi disimpan lokal pada perangkat. Pemantauan hanya aktif saat aplikasi berjalan. Aplikasi tidak mengubah lokasi sistem dan tidak mengendalikan GPS aplikasi lain.", 13, 0xFFB9C6D8.toInt()))
            addView(button("LIHAT IZIN APLIKASI") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            })
        })
        body.addView(card("ADVANCED SETTINGS") {
            addView(button("INTERVAL 3 DETIK") { intervalMs = 3000; prefs.edit().putLong("interval", intervalMs).apply(); toast("Interval 3 detik") })
            addView(button("INTERVAL 5 DETIK") { intervalMs = 5000; prefs.edit().putLong("interval", intervalMs).apply(); toast("Interval 5 detik") })
            addView(button("INTERVAL 10 DETIK") { intervalMs = 10000; prefs.edit().putLong("interval", intervalMs).apply(); toast("Interval 10 detik") })
        })
    }

    private fun card(title: String, content: LinearLayout.() -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16, 14, 16, 14)
            setBackgroundColor(0xFF12243A.toInt())
        }
        val params = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 18, 0, 0) }
        root.findViewWithTag<ScrollView>("unused")
        box.addView(text(title, 15, 0xFFFFD783.toInt(), true))
        box.content()
        return box.also { (it.layoutParams as? LinearLayout.LayoutParams)?.let { _ -> } ; it.tag = title }
    }

    private fun text(s: String, size: Int, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size.toFloat(); setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 7, 0, 7)
        }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun LinearLayout.addView(view: View) {
        addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 5 })
    }

    private fun startGps() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 71)
            return
        }
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            toast("Aktifkan layanan lokasi/GPS Android terlebih dahulu")
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            return
        }
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervalMs, 0f, this, Looper.getMainLooper())
            if (android.os.Build.VERSION.SDK_INT >= 24) {
                lm.registerGnssStatusCallback(object : GnssStatus.Callback() {
                    override fun onSatelliteStatusChanged(status: GnssStatus) {
                        satellitesVisible = status.satelliteCount
                        satellitesUsed = (0 until status.satelliteCount).count { status.usedInFix(it) }
                        runOnUiThread { satelliteText.text = "Satelit terlihat: $satellitesVisible | digunakan: $satellitesUsed" }
                    }
                }, android.os.Handler(Looper.getMainLooper()))
            }
            running = true
            statusText.text = "Status: pemantauan aktif"
            toast("Pemantauan GPS aktif")
        } catch (e: SecurityException) {
            toast("Izin lokasi belum diberikan")
        } catch (e: Exception) {
            toast("GPS tidak dapat dimulai: ${e.message}")
        }
    }

    private fun stopGps() {
        try { lm.removeUpdates(this) } catch (_: Exception) {}
        running = false
        if (::statusText.isInitialized) statusText.text = "Status: pemantauan dihentikan"
    }

    override fun onLocationChanged(location: Location) {
        lastLocation = location
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(location.time))
        val accuracy = if (location.hasAccuracy()) location.accuracy else -1f
        val quality = when {
            accuracy < 0 -> "Tidak tersedia"
            accuracy <= 10 -> "Baik"
            accuracy <= 30 -> "Sedang"
            else -> "Lemah"
        }
        val line = "$stamp,${location.latitude},${location.longitude},$accuracy,${location.speed},${location.altitude}"
        history.add(0, line)
        while (history.size > 500) history.removeAt(history.lastIndex)
        persistHistory()
        updateUi(quality)
    }

    private fun updateUi(quality: String = "—") {
        if (!::locationText.isInitialized) return
        val l = lastLocation
        if (l == null) {
            locationText.text = "Koordinat: —"
            accuracyText.text = "Akurasi: —"
            geofenceText.text = "Status area: menunggu sampel GPS"
        } else {
            locationText.text = "Koordinat: ${"%.6f".format(l.latitude)}, ${"%.6f".format(l.longitude)}"
            accuracyText.text = "Akurasi: ${if (l.hasAccuracy()) "%.1f m".format(l.accuracy) else "—"} | Kualitas: $quality | Umur sampel: ${((System.currentTimeMillis()-l.time)/1000).coerceAtLeast(0)} dtk"
            val distance = distanceMeters(l.latitude, l.longitude, centerLat, centerLon)
            val uncertainty = if (l.hasAccuracy()) l.accuracy.toDouble() else Double.POSITIVE_INFINITY
            val result = when {
                uncertainty > 50 -> "BELUM PASTI — akurasi terlalu lemah"
                distance + uncertainty <= radiusM -> "DALAM AREA"
                distance - uncertainty > radiusM -> "DI LUAR AREA"
                else -> "BELUM PASTI — dekat batas geofence"
            }
            geofenceText.text = "Jarak: ${"%.1f".format(distance)} m / Radius: ${"%.0f".format(radiusM)} m\n$result"
        }
        historyText.text = if (history.isEmpty()) "Belum ada riwayat" else history.take(8).joinToString("\n")
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val p1 = Math.toRadians(lat1); val p2 = Math.toRadians(lat2)
        val dp = Math.toRadians(lat2-lat1); val dl = Math.toRadians(lon2-lon1)
        val a = sin(dp/2).pow(2) + cos(p1)*cos(p2)*sin(dl/2).pow(2)
        return 2*r*asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    private fun persistHistory() {
        prefs.edit().putStringSet("history", history.toSet()).apply()
    }

    private fun exportCsv() {
        val content = "timestamp,latitude,longitude,accuracy_m,speed_mps,altitude_m\n" + history.asReversed().joinToString("\n")
        createExport("gps-history.csv", "text/csv", content)
    }

    private fun exportJson() {
        val rows = history.asReversed().joinToString(",\n") { row ->
            val p = row.split(",")
            """{"timestamp":"${p.getOrElse(0){""}}","latitude":${p.getOrElse(1){"null"}},"longitude":${p.getOrElse(2){"null"}},"accuracy_m":${p.getOrElse(3){"null"}},"speed_mps":${p.getOrElse(4){"null"}},"altitude_m":${p.getOrElse(5){"null"}}}"""
        }
        createExport("gps-history.json", "application/json", "[\n$rows\n]")
    }

    private fun createExport(name: String, mime: String, content: String) {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = mime
            putExtra(Intent.EXTRA_TITLE, name)
        }
        exportContent = content
        startActivityForResult(intent, 72)
    }

    private var exportContent = ""
    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 72 && resultCode == RESULT_OK) {
            data?.data?.let { uri ->
                try { contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(exportContent) }; toast("Laporan berhasil diekspor") }
                catch (e: Exception) { toast("Ekspor gagal: ${e.message}") }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 71 && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) startGps()
        else if (requestCode == 71) toast("Izin lokasi diperlukan untuk membaca GPS")
    }

    override fun onProviderEnabled(provider: String) { if (::statusText.isInitialized) statusText.text = "Status: provider $provider aktif" }
    override fun onProviderDisabled(provider: String) { if (::statusText.isInitialized) statusText.text = "Status: provider $provider nonaktif" }
    @Deprecated("Deprecated in Android API")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onPause() { super.onPause(); stopGps() }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
