package com.winweather.depth

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var tvCityName: TextView
    private lateinit var btnSceneMode: TextView
    private lateinit var weatherDepthView: WeatherDepthView
    private lateinit var tvHumidity: TextView
    private lateinit var tvWind: TextView
    private lateinit var tvUv: TextView
    private lateinit var hourlyContainer: LinearLayout
    private lateinit var dailyContainer: LinearLayout

    private val cities = WeatherRepository.DEFAULT_CITIES
    private var cityIdx = 0
    private var latestState = WeatherRepository.fallbackWeather()

    private val sceneModes = listOf("auto", "clear_day", "cloudy_day", "rain", "storm", "clear_night", "cloudy_night")
    private val sceneLabels = mapOf(
        "auto" to "Live",
        "clear_day" to "Cerah",
        "cloudy_day" to "Berawan",
        "rain" to "Hujan",
        "storm" to "Badai",
        "clear_night" to "Malam",
        "cloudy_night" to "Mlm Awan"
    )
    private var sceneModeIdx = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvCityName = findViewById(R.id.tvCityName)
        btnSceneMode = findViewById(R.id.btnSceneMode)
        weatherDepthView = findViewById(R.id.weatherDepthView)
        tvHumidity = findViewById(R.id.tvHumidity)
        tvWind = findViewById(R.id.tvWind)
        tvUv = findViewById(R.id.tvUv)
        hourlyContainer = findViewById(R.id.hourlyContainer)
        dailyContainer = findViewById(R.id.dailyContainer)

        findViewById<TextView>(R.id.btnPrevCity).setOnClickListener {
            cityIdx = (cityIdx - 1 + cities.size) % cities.size
            loadCityWeather()
        }
        findViewById<TextView>(R.id.btnNextCity).setOnClickListener {
            cityIdx = (cityIdx + 1) % cities.size
            loadCityWeather()
        }
        btnSceneMode.setOnClickListener {
            sceneModeIdx = (sceneModeIdx + 1) % sceneModes.size
            renderState()
        }

        renderState()
        loadCityWeather()
    }

    private fun loadCityWeather() {
        val city = cities[cityIdx]
        tvCityName.text = city.name
        lifecycleScope.launch {
            latestState = WeatherRepository.fetchWeather(city)
            renderState()
        }
    }

    private fun renderState() {
        val mode = sceneModes[sceneModeIdx]
        btnSceneMode.text = sceneLabels[mode] ?: "Live"
        val activeScene = if (mode == "auto") latestState.scene else mode

        weatherDepthView.updateState(
            scene = activeScene,
            temp = "${latestState.temp}°",
            cond = latestState.condition,
            feels = "Terasa ${latestState.feelsLike}°",
            hiLo = "T: ${latestState.tempMax}°   R: ${latestState.tempMin}°"
        )

        tvHumidity.text = "${latestState.humidity}%"
        tvWind.text = "${latestState.wind} km/j"
        tvUv.text = when (activeScene) {
            "clear_day" -> "Tinggi"
            "rain", "storm" -> "Rendah"
            "clear_night", "cloudy_night" -> "0 (Malam)"
            else -> "Sedang"
        }

        hourlyContainer.removeAllViews()
        for (slot in latestState.hourly) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvT = TextView(this).apply {
                text = slot.time
                setTextColor(Color.parseColor("#8EA0BC"))
                textSize = 11f
                gravity = Gravity.CENTER
            }
            val tvE = TextView(this).apply {
                text = slot.emoji
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 8)
            }
            val tvV = TextView(this).apply {
                text = "${slot.temp}°"
                setTextColor(Color.parseColor("#F4F7FC"))
                textSize = 13f
                gravity = Gravity.CENTER
            }
            col.addView(tvT)
            col.addView(tvE)
            col.addView(tvV)
            hourlyContainer.addView(col)
        }

        dailyContainer.removeAllViews()
        for (d in latestState.daily) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 10, 0, 10)
            }
            val tvDay = TextView(this).apply {
                text = d.day
                setTextColor(Color.parseColor("#E6EEF9"))
                textSize = 13f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f)
            }
            val tvEm = TextView(this).apply {
                text = d.emoji
                textSize = 16f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f)
            }
            val tvRange = TextView(this).apply {
                text = "${d.min}°  —  ${d.max}°"
                setTextColor(Color.parseColor("#DCE6F7"))
                textSize = 13f
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
            }
            row.addView(tvDay)
            row.addView(tvEm)
            row.addView(tvRange)
            dailyContainer.addView(row)
        }
    }
}
