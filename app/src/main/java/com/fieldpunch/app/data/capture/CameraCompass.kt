package com.fieldpunch.app.data.capture

import android.hardware.SensorManager
import com.fieldpunch.app.data.model.CompassHeading
import kotlin.math.abs

object CameraCompass {
    fun headingDegrees(rotationMatrix: FloatArray): Float {
        val orientation = FloatArray(3)
        SensorManager.getOrientation(rotationMatrix, orientation)
        val pitchDegrees = Math.toDegrees(orientation[1].toDouble())
        val matrix = if (abs(pitchDegrees) >= 45.0) {
            val remapped = FloatArray(9)
            SensorManager.remapCoordinateSystem(
                rotationMatrix,
                SensorManager.AXIS_X,
                SensorManager.AXIS_Z,
                remapped,
            )
            remapped
        } else {
            rotationMatrix
        }
        val heading = FloatArray(3)
        SensorManager.getOrientation(matrix, heading)
        return CompassHeading.normalize(Math.toDegrees(heading[0].toDouble()).toFloat())
    }

    fun shouldRemapForUprightPortrait(pitchDegrees: Double): Boolean = abs(pitchDegrees) >= 45.0
}
