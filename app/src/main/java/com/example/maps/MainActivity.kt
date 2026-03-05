package com.example.maps

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.maps.databinding.ActivityMainBinding
import com.mapbox.geojson.Point
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.MapboxMap
import com.mapbox.maps.Style
import com.mapbox.maps.extension.style.expressions.dsl.generated.eq
import com.mapbox.maps.extension.style.expressions.dsl.generated.get
import com.mapbox.maps.extension.style.expressions.dsl.generated.literal
import com.mapbox.maps.extension.style.layers.addLayer
import com.mapbox.maps.extension.style.layers.generated.FillExtrusionLayer
import com.mapbox.maps.extension.style.sources.addSource
import com.mapbox.maps.extension.style.sources.generated.RasterDemSource
import com.mapbox.maps.extension.style.terrain.generated.Terrain
import com.mapbox.maps.extension.style.terrain.generated.removeTerrain
import com.mapbox.maps.extension.style.terrain.generated.setTerrain
import com.mapbox.maps.plugin.LocationPuck2D
import com.mapbox.maps.plugin.annotation.annotations
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions
import com.mapbox.maps.plugin.annotation.generated.createPointAnnotationManager
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.viewport.viewport

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var pointAnnotationManager: PointAnnotationManager
    private val markerPoint = Point.fromLngLat(73.15059376771369, 33.52934115846456)
    private var is3DEnabled = false
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it }) {
            initLocationComponent()
            setupViewport()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.mapView.mapboxMap.loadStyle(Style.STANDARD) {
            checkPermissions()
            setupMarker()
        }

        binding.mapView.mapboxMap.setCamera(
            CameraOptions.Builder()
                .center(markerPoint)
                .zoom(14.0)
                .build()
        )
    }

    private fun setupMarker() {
        pointAnnotationManager = binding.mapView.annotations.createPointAnnotationManager()

        val bitmap = bitmapFromDrawableRes(R.drawable.vector)
        val pointAnnotationOptions = PointAnnotationOptions()
            .withPoint(markerPoint)
            .apply {
                bitmap?.let { withIconImage(it) }
            }
            .withIconSize(1.2)
        pointAnnotationManager.create(pointAnnotationOptions)

        pointAnnotationManager.addClickListener { _ ->
            true // return true if click is handled
        }
    }

    private fun bitmapFromDrawableRes(resourceId: Int): Bitmap? {
        return AppCompatResources.getDrawable(this, resourceId)?.toBitmap()
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            initLocationComponent()
            setupViewport()
        } else {
            requestPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun initLocationComponent() {
        val locationComponentPlugin = binding.mapView.location
        locationComponentPlugin.updateSettings {
            this.enabled = true
            this.locationPuck = LocationPuck2D()
            this.pulsingEnabled = true
        }
    }

    private fun setupViewport() {
        val viewportPlugin = binding.mapView.viewport
        viewportPlugin.transitionTo(viewportPlugin.makeFollowPuckViewportState())
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val mapboxMap = binding.mapView.mapboxMap
        return when (item.itemId) {
            R.id.default_map -> {
                mapboxMap.loadStyle(Style.STANDARD)
                true
            }
            R.id.hybrid_map -> {
                mapboxMap.loadStyle(Style.SATELLITE_STREETS)
                true
            }
            R.id.satellite_map -> {
                mapboxMap.loadStyle(Style.SATELLITE)
                true
            }
            R.id.terrain -> {
                mapboxMap.loadStyle(Style.OUTDOORS)
                true
            }
            R.id.toggle_3d -> {
                toggle3DView()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun toggle3DView() {
        is3DEnabled = !is3DEnabled

        val mapboxMap = binding.mapView.mapboxMap

        if (is3DEnabled) {
            enable3D(mapboxMap)
        } else {
            disable3D(mapboxMap)
        }
    }

    private fun enable3D(mapboxMap: MapboxMap) {

        mapboxMap.setCamera(
            CameraOptions.Builder()
                .pitch(60.0)
                .bearing(30.0)
                .zoom(17.0)
                .build()
        )

        mapboxMap.getStyle { style ->
            style.addSource(
                RasterDemSource.Builder("mapbox-dem")
                    .url("mapbox://mapbox.mapbox-terrain-dem-v1")
                    .build()
            )

            style.setTerrain(
                Terrain("mapbox-dem").apply {
                    exaggeration(literal(1.5))
                }
            )

            style.addLayer(
                FillExtrusionLayer("3d-buildings", "composite")
                    .sourceLayer("building")
                    .filter(
                        eq {
                            get("extrude")
                            literal("true")
                        }
                    )
                    .minZoom(15.0)
                    .fillExtrusionColor("#AAAAAA")
                    .fillExtrusionHeight(
                        get {
                            literal("height")
                        }
                    )
                    .fillExtrusionBase(
                        get {
                            literal("min_height")
                        }
                    )
                    .fillExtrusionOpacity(0.9)
            )
        }
    }

    private fun disable3D(mapboxMap: MapboxMap) {

        mapboxMap.setCamera(
            CameraOptions.Builder()
                .pitch(0.0)
                .bearing(0.0)
                .zoom(14.0)
                .build()
        )

        mapboxMap.getStyle { style ->
            style.removeStyleLayer("3d-buildings")
            style.removeStyleSource("mapbox-dem")
            style.removeTerrain()
        }
    }

}
