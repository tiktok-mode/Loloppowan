package com.example.ar

import com.example.data.TargetBox
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Converts ML Kit Pose & Face results (already transformed to PreviewView coordinates by
 * CameraX MlKitAnalyzer using COORDINATE_SYSTEM_VIEW_REFERENCED) into clean holographic
 * target boxes centered on real detected people.
 */
object PersonTracker {

    private const val POSE_MIN_LIKELIHOOD = 0.45f

    fun extractTargets(
        pose: Pose?,
        faces: List<Face>,
        viewWidth: Float,
        viewHeight: Float,
    ): List<TargetBox> {
        if (viewWidth <= 1f || viewHeight <= 1f) return emptyList()

        val result = mutableListOf<TargetBox>()

        // 1. Add all detected faces projected into chest/upper-body holographic shields
        for (face in faces) {
            val box = face.boundingBox
            if (box.width() < 18 || box.height() < 18) continue

            val faceCx = box.exactCenterX()
            val faceCy = box.exactCenterY()
            val targetW = (box.width() * 1.95f).coerceIn(viewWidth * 0.16f, viewWidth * 0.58f)
            val targetH = (box.height() * 2.75f).coerceIn(viewHeight * 0.14f, viewHeight * 0.58f)
            // Shift center slightly down toward the upper torso/chest so it feels like laser tag!
            val torsoCy = (faceCy + box.height() * 0.72f).coerceIn(targetH * 0.4f, viewHeight - targetH * 0.3f)
            val torsoCx = faceCx.coerceIn(targetW * 0.25f, viewWidth - targetW * 0.25f)

            val id = face.trackingId ?: (1000 + result.size)
            result.add(
                TargetBox(
                    id = id,
                    centerX = torsoCx,
                    centerY = torsoCy,
                    width = targetW,
                    height = targetH,
                )
            )
        }

        // 2. Add full-body Pose torso target (catches people turned away, from side, or far!)
        if (pose != null && pose.allPoseLandmarks.isNotEmpty()) {
            val poseTarget = buildPoseTarget(pose, viewWidth, viewHeight)
            if (poseTarget != null) {
                val overlapsExisting = result.any { existing ->
                    val dx = abs(existing.centerX - poseTarget.centerX)
                    val dy = abs(existing.centerY - poseTarget.centerY)
                    dx < max(existing.width, poseTarget.width) * 0.55f &&
                        dy < max(existing.height, poseTarget.height) * 0.55f
                }
                if (!overlapsExisting) {
                    result.add(poseTarget)
                }
            }
        }

        return result
    }

    private fun buildPoseTarget(
        pose: Pose,
        viewWidth: Float,
        viewHeight: Float,
    ): TargetBox? {
        val leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val nose = pose.getPoseLandmark(PoseLandmark.NOSE)

        val coreLandmarks = listOfNotNull(leftShoulder, rightShoulder, leftHip, rightHip)
            .filter { it.inFrameLikelihood >= POSE_MIN_LIKELIHOOD }

        if (coreLandmarks.size >= 2) {
            var minX = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var minY = Float.MAX_VALUE
            var maxY = Float.MIN_VALUE
            for (lm in coreLandmarks) {
                minX = min(minX, lm.position.x)
                maxX = max(maxX, lm.position.x)
                minY = min(minY, lm.position.y)
                maxY = max(maxY, lm.position.y)
            }

            val rawW = maxX - minX
            val rawH = maxY - minY
            val cx = ((minX + maxX) * 0.5f).coerceIn(0f, viewWidth)
            val cy = ((minY + maxY) * 0.5f).coerceIn(0f, viewHeight)
            val width = max(rawW * 1.45f, viewWidth * 0.22f).coerceAtMost(viewWidth * 0.72f)
            val height = max(rawH * 1.45f, width * 1.25f).coerceAtMost(viewHeight * 0.75f)

            return TargetBox(
                id = 5000,
                centerX = cx,
                centerY = cy,
                width = width,
                height = height,
            )
        }

        // Fallback if only head + one shoulder visible
        val head = nose?.takeIf { it.inFrameLikelihood >= POSE_MIN_LIKELIHOOD } ?: return null
        val shoulder = listOfNotNull(leftShoulder, rightShoulder)
            .firstOrNull { it.inFrameLikelihood >= POSE_MIN_LIKELIHOOD } ?: return null

        val dist = max(abs(head.position.y - shoulder.position.y), viewWidth * 0.08f)
        val cx = ((head.position.x + shoulder.position.x) * 0.5f).coerceIn(0f, viewWidth)
        val cy = (shoulder.position.y + dist * 0.45f).coerceIn(0f, viewHeight)
        return TargetBox(
            id = 5001,
            centerX = cx,
            centerY = cy,
            width = (dist * 2.1f).coerceIn(viewWidth * 0.18f, viewWidth * 0.55f),
            height = (dist * 2.6f).coerceIn(viewHeight * 0.18f, viewHeight * 0.55f),
        )
    }
}
