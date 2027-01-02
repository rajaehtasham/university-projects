package com.irontitan.jme.locker;

import com.irontitan.jme.PlayerModel;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.FloatBuffer;

/**
 * Real-time CPU cloth-peel deforming shirt mesh built directly from the player's
 * active GPU-skinned UpperGarment geometry & exact PBR material.
 *
 * Strictly zero duplicate clothing meshes:
 * - Only ONE dynamic Geometry ("RemovableShirtDynamic") is attached to the character's garmentHost.
 * - While worn normally, the original GPU-skinned UpperGarment is visible and this mesh is hidden.
 * - During shirt removal / putting back on, the original UpperGarment hides at the exact peel moment
 *   and this mesh smoothly deforms in local character space:
 *     1. Lower waist hem lifts directly with both gripping hands, gathering cloth naturally over bare abs & chest.
 *     2. Sleeves follow the live 2-segment shoulder->elbow->hand arm pose (zero T-pose pop!) and slide cleanly off.
 *     3. Gathered shirt arches forward & up above the 1.84m head crown with generous clearance (zero head clipping!).
 *     4. Right hand carries the gathered shirt smoothly down to the side and sets it aside cleanly.
 */
public final class RemovableShirtAnimator {

    private static final float WAIST_Y = 0.905f;
    private static final float TOP_Y = 1.535f;
    private static final float TORSO_ARM_SPLIT_X = 0.205f;

    private Geometry dynamicGeo;
    private Mesh dynamicMesh;
    private UpperGarment builtForStyle;
    private int vertCount = 0;

    // Cached rest-pose vertex data (in character meters)
    private float[] restX;
    private float[] restY;
    private float[] restZ;
    private float[] restNx;
    private float[] restNy;
    private float[] restNz;
    private byte[] armSide;      // 0 = torso, +1 = left sleeve, -1 = right sleeve
    private float[] armAlong;    // 0..1 along sleeve from shoulder root to cuff
    private float[] armRadialY;  // local vertical offset around rest arm axis
    private float[] armRadialZ;  // local depth offset around rest arm axis
    private float maxSleeveSpan = 0.44f;

    private FloatBuffer posBuf;
    private FloatBuffer normBuf;

    // Reusable scratch vectors (zero per-frame allocations)
    private final Vector3f dirU = new Vector3f();
    private final Vector3f dirV = new Vector3f();
    private final Vector3f dirW = new Vector3f();
    private final Vector3f segStart = new Vector3f();
    private final Vector3f segEnd = new Vector3f();
    private final Vector3f pt = new Vector3f();

    /**
     * Ensures the dynamic cloth mesh matches the player's currently equipped UpperGarment
     * (rebuilding cleanly if the player switched sportswear style in the locker room).
     */
    public boolean prepareForPlayer(PlayerModel playerModel) {
        Geometry srcGeo = playerModel.getUpperGarmentGeometry();
        Node host = playerModel.getGarmentHostNode();
        if (srcGeo == null || host == null || srcGeo.getMesh() == null) {
            return false;
        }
        UpperGarment style = playerModel.getActiveUpperGarment();
        if (dynamicGeo != null && builtForStyle == style && dynamicGeo.getParent() == host) {
            dynamicGeo.setMaterial(srcGeo.getMaterial());
            return true;
        }

        // Clean up any previous dynamic mesh before rebuilding (prevents any duplicate meshes)
        cleanup();

        Mesh src = srcGeo.getMesh();
        VertexBuffer srcPosVb = src.getBuffer(VertexBuffer.Type.BindPosePosition);
        if (srcPosVb == null) {
            srcPosVb = src.getBuffer(VertexBuffer.Type.Position);
        }
        VertexBuffer srcNormVb = src.getBuffer(VertexBuffer.Type.BindPoseNormal);
        if (srcNormVb == null) {
            srcNormVb = src.getBuffer(VertexBuffer.Type.Normal);
        }
        VertexBuffer srcUvVb = src.getBuffer(VertexBuffer.Type.TexCoord);
        VertexBuffer srcTanVb = src.getBuffer(VertexBuffer.Type.BindPoseTangent);
        if (srcTanVb == null) {
            srcTanVb = src.getBuffer(VertexBuffer.Type.Tangent);
        }
        IndexBuffer srcIdx = src.getIndexBuffer();
        if (srcPosVb == null || srcNormVb == null || srcIdx == null) {
            return false;
        }

        vertCount = src.getVertexCount();
        FloatBuffer sp = (FloatBuffer) srcPosVb.getDataReadOnly();
        FloatBuffer sn = (FloatBuffer) srcNormVb.getDataReadOnly();

        restX = new float[vertCount];
        restY = new float[vertCount];
        restZ = new float[vertCount];
        restNx = new float[vertCount];
        restNy = new float[vertCount];
        restNz = new float[vertCount];
        armSide = new byte[vertCount];
        armAlong = new float[vertCount];
        armRadialY = new float[vertCount];
        armRadialZ = new float[vertCount];

        float maxAbsX = TORSO_ARM_SPLIT_X + 0.12f;
        for (int i = 0; i < vertCount; i++) {
            float x = sp.get(i * 3);
            float y = sp.get(i * 3 + 1);
            float z = sp.get(i * 3 + 2);
            restX[i] = x;
            restY[i] = y;
            restZ[i] = z;
            restNx[i] = sn.get(i * 3);
            restNy[i] = sn.get(i * 3 + 1);
            restNz[i] = sn.get(i * 3 + 2);
            if (Math.abs(x) > maxAbsX) {
                maxAbsX = Math.abs(x);
            }
        }
        maxSleeveSpan = Math.max(0.14f, maxAbsX - TORSO_ARM_SPLIT_X);

        // Classify torso vs left/right sleeve vertices using rest T-pose shoulder axis (y = 1.445, z = -0.062)
        for (int i = 0; i < vertCount; i++) {
            float ax = Math.abs(restX[i]);
            if (ax > TORSO_ARM_SPLIT_X && restY[i] > 1.24f) {
                armSide[i] = (byte) (restX[i] > 0f ? 1 : -1);
                armAlong[i] = FastMath.clamp((ax - TORSO_ARM_SPLIT_X) / maxSleeveSpan, 0f, 1f);
                armRadialY[i] = restY[i] - 1.445f;
                armRadialZ[i] = restZ[i] - (-0.062f);
            } else {
                armSide[i] = 0;
            }
        }

        // Build standalone non-skinned dynamic Mesh (omits BoneIndex/BoneWeight so SkinningControl never interferes)
        dynamicMesh = new Mesh();
        posBuf = BufferUtils.createFloatBuffer(vertCount * 3);
        normBuf = BufferUtils.createFloatBuffer(vertCount * 3);
        for (int i = 0; i < vertCount; i++) {
            posBuf.put(restX[i]).put(restY[i]).put(restZ[i]);
            normBuf.put(restNx[i]).put(restNy[i]).put(restNz[i]);
        }
        posBuf.flip();
        normBuf.flip();
        dynamicMesh.setBuffer(VertexBuffer.Type.Position, 3, posBuf);
        dynamicMesh.setBuffer(VertexBuffer.Type.Normal, 3, normBuf);

        if (srcUvVb != null) {
            FloatBuffer su = (FloatBuffer) srcUvVb.getDataReadOnly();
            FloatBuffer uvCopy = BufferUtils.createFloatBuffer(vertCount * 2);
            for (int i = 0; i < vertCount * 2; i++) {
                uvCopy.put(su.get(i));
            }
            uvCopy.flip();
            dynamicMesh.setBuffer(VertexBuffer.Type.TexCoord, 2, uvCopy);
        }
        if (srcTanVb != null) {
            FloatBuffer st = (FloatBuffer) srcTanVb.getDataReadOnly();
            FloatBuffer tanCopy = BufferUtils.createFloatBuffer(vertCount * 4);
            for (int i = 0; i < vertCount * 4; i++) {
                tanCopy.put(st.get(i));
            }
            tanCopy.flip();
            dynamicMesh.setBuffer(VertexBuffer.Type.Tangent, 4, tanCopy);
        }

        int idxCount = srcIdx.size();
        int[] indices = new int[idxCount];
        for (int i = 0; i < idxCount; i++) {
            indices[i] = srcIdx.get(i);
        }
        dynamicMesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(indices));
        dynamicMesh.setDynamic();
        dynamicMesh.updateBound();
        dynamicMesh.updateCounts();

        dynamicGeo = new Geometry("RemovableShirtDynamic", dynamicMesh);
        dynamicGeo.setMaterial(srcGeo.getMaterial());
        dynamicGeo.setShadowMode(ShadowMode.Cast);
        dynamicGeo.setCullHint(Spatial.CullHint.Always);
        host.attachChild(dynamicGeo);
        builtForStyle = style;
        return true;
    }

    public void setVisible(boolean visible) {
        if (dynamicGeo != null) {
            dynamicGeo.setCullHint(visible ? Spatial.CullHint.Inherit : Spatial.CullHint.Always);
        }
    }

    /**
     * Deforms the removable shirt mesh seamlessly along the active shirt-removal / put-on trajectory.
     *
     * @param lift01  0 = seated naturally on waist/chest, 1 = hem lifted & gathered cleanly to shoulder/collar height
     * @param head01  0 = at shoulder height, 1 = cleared smoothly forward & completely above the 1.84m head crown
     * @param aside01 0 = held overhead in both hands, 1 = carried down to right side & set cleanly aside
     * @param shL/elL/haL live character-space left shoulder, elbow, and hand positions
     * @param shR/elR/haR live character-space right shoulder, elbow, and hand positions
     */
    public void updateClothDeform(float lift01, float head01, float aside01,
                                  Vector3f shL, Vector3f elL, Vector3f haL,
                                  Vector3f shR, Vector3f elR, Vector3f haR) {
        if (dynamicGeo == null || dynamicMesh == null || vertCount == 0) {
            return;
        }
        float lift = FastMath.clamp(lift01, 0f, 1f);
        float head = FastMath.clamp(head01, 0f, 1f);
        float aside = FastMath.clamp(aside01, 0f, 1f);

        // Smooth cloth trajectory anchored directly to live gripping hands (zero floating gap!)
        float avgHandY = (haL.y + haR.y) * 0.5f;
        float avgHandZ = (haL.z + haR.z) * 0.5f;
        float gripHalfW = Math.max(0.15f, (haL.x - haR.x) * 0.5f);

        // Hem rises directly in sync with both gripping hands
        float hemY = FastMath.interpolateLinear(lift, WAIST_Y, Math.max(1.38f, avgHandY - 0.02f));
        float headArc = FastMath.sin(head * FastMath.PI);
        // Overhead shirt center tracks straight between haL and haR (physically held in both hands!)
        float targetOverCenterY = avgHandY + 0.04f;
        float targetOverCenterZ = avgHandZ + 0.02f;
        float torsoScaleX = FastMath.interpolateLinear(head, 1.0f, Math.min(1.05f, gripHalfW / 0.195f));
        float sleevePeel = smoothStep(FastMath.clamp(lift * 0.48f + head * 0.94f, 0f, 1f));
        float sleeveCoverage = FastMath.clamp(maxSleeveSpan / 0.46f, 0.25f, 0.96f);

        // Bundle target center when right hand carries the removed shirt down to the right side
        float bundleAnchorX = haR.x - 0.02f;
        float bundleAnchorY = haR.y - 0.08f;
        float bundleAnchorZ = haR.z + 0.02f;
        float setDownScale = (aside > 0.78f)
                ? FastMath.clamp(1.0f - smoothStep((aside - 0.78f) / 0.22f) * 0.70f, 0.28f, 1.0f)
                : 1.0f;

        posBuf.clear();
        normBuf.clear();

        for (int i = 0; i < vertCount; i++) {
            float rx = restX[i];
            float ry = restY[i];
            float rz = restZ[i];
            float nx = restNx[i];
            float ny = restNy[i];
            float nz = restNz[i];

            float px;
            float py;
            float pz;

            if (armSide[i] == 0) {
                // --- TORSO FABRIC: progressive bottom-up hem gathering physically gripped by both hands ---
                float u = FastMath.clamp((ry - WAIST_Y) / (TOP_Y - WAIST_Y), 0f, 1f);
                float gatheredY = hemY + u * FastMath.interpolateLinear(lift, TOP_Y - WAIST_Y, 0.25f);
                py = FastMath.interpolateLinear(lift, ry, gatheredY);

                // Generous baseline chest/torso clearance (+22mm) prevents any pec poke-through during lift
                float foldWave = FastMath.sin(u * 15.0f + lift * 7.5f) * 0.0055f * lift * (1f - 0.4f * head);
                float radialClear = 0.020f + (FastMath.sin(lift * FastMath.PI) * 0.026f * (1f - 0.40f * u)
                        + lift * 0.022f
                        + headArc * 0.042f) + foldWave;

                float rLen = FastMath.sqrt(nx * nx + nz * nz);
                float outX = (rLen > 1e-4f) ? (nx / rLen) : (rx >= 0f ? 1f : -1f);
                float outZ = (rLen > 1e-4f) ? (nz / rLen) : 1f;

                // Lower hem outer corners track cleanly toward gripping hands' X & Z!
                float hemPinch = (1f - u) * (1f - u) * lift * (1f - head);
                float handReachX = rx * (1f + 0.16f * hemPinch);
                px = handReachX * torsoScaleX + outX * radialClear;
                pz = rz + outZ * radialClear + lift * 0.040f * (1f - 0.45f * u);

                // During overhead pass (head > 0), smoothly anchor gathered cloth directly between haL & haR!
                if (head > 0.001f) {
                    float hT = smoothStep(head);
                    float localBundleX = rx * torsoScaleX * 0.96f;
                    float localBundleY = (u - 0.35f) * 0.24f;
                    float localBundleZ = rz * 0.65f + headArc * 0.04f;
                    px = FastMath.interpolateLinear(hT, px, localBundleX);
                    py = FastMath.interpolateLinear(hT, py, targetOverCenterY + localBundleY);
                    pz = FastMath.interpolateLinear(hT, pz, targetOverCenterZ + localBundleZ);
                }
            } else {
                // --- SLEEVE FABRIC: seamless C1 shoulder blend -> live arm polyline -> slides smoothly off arms ---
                boolean isLeft = (armSide[i] > 0);
                Vector3f sh = isLeft ? shL : shR;
                Vector3f el = isLeft ? elL : elR;
                Vector3f ha = isLeft ? haL : haR;

                float uSh = FastMath.clamp((ry - WAIST_Y) / (TOP_Y - WAIST_Y), 0f, 1f);
                float torsoPy = FastMath.interpolateLinear(lift, ry, hemY + uSh * FastMath.interpolateLinear(lift, TOP_Y - WAIST_Y, 0.25f));
                float rLenSh = FastMath.sqrt(nx * nx + nz * nz);
                float outXSh = (rLenSh > 1e-4f) ? (nx / rLenSh) : (isLeft ? 1f : -1f);
                float outZSh = (rLenSh > 1e-4f) ? (nz / rLenSh) : 1f;
                float clearSh = 0.020f + lift * 0.022f + headArc * 0.042f;
                float torsoPx = rx * torsoScaleX + outXSh * clearSh;
                float torsoPz = rz + outZSh * clearSh;

                float effectiveAlong = armAlong[i] * sleeveCoverage * (1.0f - sleevePeel * 0.85f);
                evalArmSleevePoint(sh, el, ha, effectiveAlong, armRadialY[i], armRadialZ[i], pt);

                float armBlend = smoothStep(FastMath.clamp(armAlong[i] / 0.24f, 0f, 1f));
                float sx = FastMath.interpolateLinear(armBlend, torsoPx, pt.x);
                float sy = FastMath.interpolateLinear(armBlend, torsoPy, pt.y);
                float sz = FastMath.interpolateLinear(armBlend, torsoPz, pt.z);

                // Gather peeled sleeves right into the hand-held overhead bundle!
                float bundleX = (isLeft ? haL.x * 0.86f : haR.x * 0.86f) + armRadialY[i] * 0.35f;
                float bundleY = targetOverCenterY - armAlong[i] * 0.09f + armRadialY[i] * 0.45f;
                float bundleZ = targetOverCenterZ + armRadialZ[i] * 0.55f;

                px = FastMath.interpolateLinear(sleevePeel, sx, bundleX);
                py = FastMath.interpolateLinear(sleevePeel, sy, bundleY);
                pz = FastMath.interpolateLinear(sleevePeel, sz, bundleZ);
            }

            // Stage 4: Right hand lowers the removed shirt bundle neatly down to the right side
            if (aside > 0.001f) {
                float aT = smoothStep(aside);
                float relX = (px) * 0.54f * setDownScale;
                float relY = (py - targetOverCenterY) * 0.72f * setDownScale;
                float relZ = (pz - targetOverCenterZ) * 0.58f * setDownScale;
                float drapeSag = -Math.abs(relX) * 0.35f;
                float targetX = bundleAnchorX + relX;
                float targetY = bundleAnchorY + relY + drapeSag;
                float targetZ = bundleAnchorZ + relZ;

                px = FastMath.interpolateLinear(aT, px, targetX);
                py = FastMath.interpolateLinear(aT, py, targetY);
                pz = FastMath.interpolateLinear(aT, pz, targetZ);
            }

            posBuf.put(px).put(py).put(pz);
            normBuf.put(nx).put(ny).put(nz);
        }

        posBuf.flip();
        normBuf.flip();
        dynamicMesh.getBuffer(VertexBuffer.Type.Position).updateData(posBuf);
        dynamicMesh.getBuffer(VertexBuffer.Type.Normal).updateData(normBuf);
        dynamicMesh.updateBound();
    }

    /**
     * Evaluates a cross-section point around the live 2-segment shoulder->elbow->hand tube
     * so sleeves track the character's arms cleanly without ever popping into T-pose.
     */
    private void evalArmSleevePoint(Vector3f sh, Vector3f el, Vector3f ha,
                                    float along01, float radialY, float radialZ,
                                    Vector3f out) {
        float t = FastMath.clamp(along01, 0f, 1f);
        if (t <= 0.52f) {
            float s = t / 0.52f;
            segStart.set(sh);
            segEnd.set(el);
            out.interpolateLocal(segStart, segEnd, s);
        } else {
            float s = (t - 0.52f) / 0.48f;
            segStart.set(el);
            segEnd.set(ha);
            out.interpolateLocal(segStart, segEnd, s);
        }

        dirU.set(segEnd).subtractLocal(segStart);
        if (dirU.lengthSquared() < 1e-5f) {
            dirU.set(0f, -1f, 0f);
        } else {
            dirU.normalizeLocal();
        }

        // Build clean orthonormal frame (dirV, dirW) perpendicular to arm bone axis dirU
        Vector3f ref = (Math.abs(dirU.z) < 0.90f) ? Vector3f.UNIT_Z : Vector3f.UNIT_Y;
        ref.cross(dirU, dirV).normalizeLocal();
        dirU.cross(dirV, dirW).normalizeLocal();

        // Snug tailored sleeve fit (+2% clearance) around the live arm polyline
        float radScale = 1.02f;
        out.addLocal(dirV.mult(radialY * radScale));
        out.addLocal(dirW.mult(radialZ * radScale));
    }

    private static float smoothStep(float t) {
        float c = FastMath.clamp(t, 0f, 1f);
        return c * c * (3f - 2f * c);
    }

    public void cleanup() {
        if (dynamicGeo != null) {
            dynamicGeo.removeFromParent();
            dynamicGeo = null;
        }
        dynamicMesh = null;
        builtForStyle = null;
        vertCount = 0;
    }
}
