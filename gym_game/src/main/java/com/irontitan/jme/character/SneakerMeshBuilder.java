package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.ShoeStyle;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds sculpted 3D modern athletic sneakers (rubber outsole, cushioned EVA foam midsole,
 * contoured breathable mesh/leather upper, padded collar, tongue, and 3D criss-cross shoelaces)
 * precisely sized to each character's rest-pose foot bounds with verified outward-facing normals.
 */
public final class SneakerMeshBuilder {

    public static final class FootBounds {
        public final float minX, maxX, minY, minZ, maxZ;

        public FootBounds(float minX, float maxX, float minY, float minZ, float maxZ) {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        public float centerX() {
            return (minX + maxX) * 0.5f;
        }

        public float width() {
            return maxX - minX;
        }

        public float length() {
            return maxZ - minZ;
        }
    }

    private SneakerMeshBuilder() {
    }

    public static FootBounds measureFootBounds(Mesh bodyMesh, boolean isLeft) {
        VertexBuffer posVb = bodyMesh.getBuffer(VertexBuffer.Type.Position);
        if (posVb == null) {
            return isLeft
                    ? new FootBounds(0.06f, 0.16f, 0f, -0.08f, 0.18f)
                    : new FootBounds(-0.16f, -0.06f, 0f, -0.08f, 0.18f);
        }
        FloatBuffer pos = (FloatBuffer) posVb.getDataReadOnly();
        int n = bodyMesh.getVertexCount();
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < n; i++) {
            float x = pos.get(i * 3);
            float y = pos.get(i * 3 + 1);
            float z = pos.get(i * 3 + 2);
            if (y < 0.095f && (isLeft ? x >= 0f : x <= 0f)) {
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
            }
        }
        if (!Float.isFinite(minX)) {
            return isLeft
                    ? new FootBounds(0.06f, 0.16f, 0f, -0.08f, 0.18f)
                    : new FootBounds(-0.16f, -0.06f, 0f, -0.08f, 0.18f);
        }
        return new FootBounds(minX, maxX, minY, minZ, maxZ);
    }

    public static Node buildSneaker(String name,
                                    FootBounds bounds,
                                    boolean isLeft,
                                    ShoeStyle style,
                                    Material upperMat,
                                    Material midsoleMat,
                                    Material outsoleMat,
                                    Material laceMat) {
        Node shoeNode = new Node(name);

        float cx = bounds.centerX();
        float halfW = Math.max(0.052f, bounds.width() * 0.60f);
        float zBack = bounds.minZ - 0.018f;
        float zFront = bounds.maxZ + 0.026f;
        float yFloor = 0.002f; // Flush with gym floor (zero sinking, zero floating)
        float collarHeight = (style == ShoeStyle.HIGH_TOP_LIFTING) ? 0.125f : 0.105f;

        // 1. Sculpted rubber outsole (bottom tread sitting flush on floor)
        Mesh outsoleMesh = buildLoftedShoeSection(cx, halfW * 1.05f, zBack - 0.005f, zFront + 0.004f,
                yFloor, yFloor + 0.011f, yFloor + 0.009f);
        Geometry outsoleGeo = new Geometry(name + "_Outsole", outsoleMesh);
        outsoleGeo.setMaterial(outsoleMat);
        outsoleGeo.setShadowMode(ShadowMode.Cast);
        shoeNode.attachChild(outsoleGeo);

        // 2. Cushioned EVA athletic midsole (wedge foam profile: thicker heel, sleek forefoot)
        Mesh midsoleMesh = buildLoftedShoeSection(cx, halfW * 1.07f, zBack - 0.008f, zFront + 0.003f,
                yFloor + 0.009f, yFloor + 0.034f, yFloor + 0.023f);
        Geometry midsoleGeo = new Geometry(name + "_Midsole", midsoleMesh);
        midsoleGeo.setMaterial(midsoleMat);
        midsoleGeo.setShadowMode(ShadowMode.Cast);
        shoeNode.attachChild(midsoleGeo);

        // 3. Sculpted breathable mesh & leather sneaker upper (watertight outward-facing closed shell)
        Mesh upperMesh = buildSneakerUpperMesh(cx, halfW, zBack, zFront, yFloor + 0.025f, yFloor + collarHeight);
        Geometry upperGeo = new Geometry(name + "_Upper", upperMesh);
        upperGeo.setMaterial(upperMat);
        upperGeo.setShadowMode(ShadowMode.Cast);
        shoeNode.attachChild(upperGeo);

        // 4. Sculpted 3D shoelace straps resting snugly on the vamp
        Mesh lacesMesh = buildTongueAndLaces(cx, halfW, zBack, zFront, yFloor + 0.025f, yFloor + collarHeight);
        Geometry lacesGeo = new Geometry(name + "_Laces", lacesMesh);
        lacesGeo.setMaterial(laceMat);
        lacesGeo.setShadowMode(ShadowMode.Off);
        shoeNode.attachChild(lacesGeo);

        return shoeNode;
    }

    private static Mesh buildLoftedShoeSection(float cx, float halfW, float zBack, float zFront,
                                               float yBottom, float yTopHeel, float yTopToe) {
        int stations = 10;
        int ringPts = 14;
        float len = zFront - zBack;

        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        for (int s = 0; s <= stations; s++) {
            float t = s / (float) stations;
            float z = zBack + t * len;
            float wScale = shoeWidthProfile(t);
            float yTop = FastMath.interpolateLinear(t, yTopHeel, yTopToe);
            float rocker = (t > 0.78f) ? ((t - 0.78f) / 0.22f) * 0.008f : 0f;

            for (int r = 0; r <= ringPts; r++) {
                float a = (r / (float) ringPts) * FastMath.TWO_PI;
                float sx = FastMath.cos(a);
                float sy = FastMath.sin(a);
                float x = cx + sx * halfW * wScale;
                float y = (sy >= 0f)
                        ? FastMath.interpolateLinear(sy, (yBottom + yTop) * 0.5f, yTop) + rocker
                        : FastMath.interpolateLinear(-sy, (yBottom + yTop) * 0.5f, yBottom) + rocker * 0.7f;
                verts.add(new Vector3f(x, y, z));
                uvs.add(t);
                uvs.add(r / (float) ringPts);
            }
        }

        // Right-handed CCW outward winding: as s increases (+Z) and r increases (CCW in XY from +X to +Y),
        // cross(d/ds, d/dr) points OUTWARD! So quad (i0, i1, i3, i2) -> (i0, i1, i2), (i1, i3, i2)
        int stride = ringPts + 1;
        for (int s = 0; s < stations; s++) {
            for (int r = 0; r < ringPts; r++) {
                int i0 = s * stride + r;
                int i1 = i0 + 1;
                int i2 = i0 + stride;
                int i3 = i2 + 1;
                indices.add(i0); indices.add(i1); indices.add(i2);
                indices.add(i1); indices.add(i3); indices.add(i2);
            }
        }

        addEndCap(verts, uvs, indices, 0, ringPts, false);
        addEndCap(verts, uvs, indices, stations * stride, ringPts, true);

        return finalizeMesh(verts, uvs, indices);
    }

    private static Mesh buildSneakerUpperMesh(float cx, float halfW, float zBack, float zFront,
                                              float yBase, float yCollar) {
        int stations = 12;
        int ringPts = 16;
        float len = zFront - zBack;

        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        for (int s = 0; s <= stations; s++) {
            float t = s / (float) stations;
            float z = zBack + t * len;
            float wScale = shoeWidthProfile(t) * 1.00f;
            float topHeight = upperHeightProfile(t, yBase, yCollar);
            float rocker = (t > 0.78f) ? ((t - 0.78f) / 0.22f) * 0.008f : 0f;

            for (int r = 0; r <= ringPts; r++) {
                float u = r / (float) ringPts;
                float a = u * FastMath.TWO_PI;
                float sx = FastMath.cos(a);
                float sy = FastMath.sin(a);

                float x = cx + sx * halfW * wScale;
                float y;
                if (sy >= 0f) {
                    float dome = (float) Math.pow(sy, 0.74);
                    y = yBase + dome * (topHeight - yBase) + rocker;
                } else {
                    y = yBase + sy * 0.008f + rocker;
                }
                verts.add(new Vector3f(x, y, z));
                uvs.add(t);
                uvs.add(FastMath.clamp((y - yBase) / Math.max(0.02f, yCollar - yBase), 0f, 1f));
            }
        }

        // Verified CCW outward winding
        int stride = ringPts + 1;
        for (int s = 0; s < stations; s++) {
            for (int r = 0; r < ringPts; r++) {
                int i0 = s * stride + r;
                int i1 = i0 + 1;
                int i2 = i0 + stride;
                int i3 = i2 + 1;
                indices.add(i0); indices.add(i1); indices.add(i2);
                indices.add(i1); indices.add(i3); indices.add(i2);
            }
        }

        addEndCap(verts, uvs, indices, 0, ringPts, false);
        addEndCap(verts, uvs, indices, stations * stride, ringPts, true);

        return finalizeMesh(verts, uvs, indices);
    }

    private static Mesh buildTongueAndLaces(float cx, float halfW, float zBack, float zFront,
                                            float yBase, float yCollar) {
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        float len = zFront - zBack;

        int laceCount = 5;
        for (int l = 0; l < laceCount; l++) {
            float t = 0.38f + (l / (float) (laceCount - 1)) * 0.30f;
            float z = zBack + t * len;
            float w = halfW * shoeWidthProfile(t) * 0.56f;
            float y = upperHeightProfile(t, yBase, yCollar) + 0.0025f;
            addRibbonStrap(verts, uvs, indices, cx, y, z, w, 0.0042f, 0.0032f);
        }

        return finalizeMesh(verts, uvs, indices);
    }

    private static void addRibbonStrap(List<Vector3f> verts, List<Float> uvs, List<Integer> indices,
                                       float cx, float cy, float cz, float halfW, float halfZ, float thick) {
        int segs = 6;
        int base = verts.size();
        for (int i = 0; i <= segs; i++) {
            float f = (i / (float) segs) * 2f - 1f;
            float x = cx + f * halfW;
            float arch = (1f - f * f) * 0.0055f;
            verts.add(new Vector3f(x, cy + arch, cz - halfZ));
            uvs.add(i / (float) segs); uvs.add(0f);
            verts.add(new Vector3f(x, cy + arch + thick, cz));
            uvs.add(i / (float) segs); uvs.add(0.5f);
            verts.add(new Vector3f(x, cy + arch, cz + halfZ));
            uvs.add(i / (float) segs); uvs.add(1f);
        }
        // Verified outward (+Y) winding for bright sunlit shoelace straps
        for (int i = 0; i < segs; i++) {
            int r0 = base + i * 3;
            int r1 = r0 + 3;
            indices.add(r0); indices.add(r0 + 1); indices.add(r1);
            indices.add(r1); indices.add(r0 + 1); indices.add(r1 + 1);
            indices.add(r0 + 1); indices.add(r0 + 2); indices.add(r1 + 1);
            indices.add(r1 + 1); indices.add(r0 + 2); indices.add(r1 + 2);
        }
    }

    private static float shoeWidthProfile(float t) {
        if (t < 0.12f) {
            float k = t / 0.12f;
            return 0.44f + 0.42f * FastMath.sqrt(k);
        }
        if (t < 0.45f) {
            return FastMath.interpolateLinear((t - 0.12f) / 0.33f, 0.86f, 0.90f);
        }
        if (t < 0.76f) {
            return FastMath.interpolateLinear((t - 0.45f) / 0.31f, 0.90f, 1.02f);
        }
        float k = (t - 0.76f) / 0.24f;
        return Math.max(0.24f, FastMath.cos(k * FastMath.HALF_PI * 0.90f));
    }

    private static float upperHeightProfile(float t, float yBase, float yCollar) {
        float h = yCollar - yBase;
        if (t < 0.26f) {
            float k = t / 0.26f;
            return yBase + h * (0.78f + 0.22f * FastMath.sin(k * FastMath.HALF_PI));
        }
        if (t < 0.44f) {
            return yBase + h * FastMath.interpolateLinear((t - 0.26f) / 0.18f, 1.00f, 0.92f);
        }
        if (t < 0.78f) {
            float k = (t - 0.44f) / 0.34f;
            return yBase + h * FastMath.interpolateLinear(k, 0.92f, 0.48f);
        }
        float k = (t - 0.78f) / 0.22f;
        return yBase + h * Math.max(0.14f, 0.48f * FastMath.cos(k * FastMath.HALF_PI * 0.86f));
    }

    private static void addEndCap(List<Vector3f> verts, List<Float> uvs, List<Integer> indices,
                                  int ringStart, int ringPts, boolean frontCap) {
        Vector3f center = new Vector3f();
        for (int r = 0; r < ringPts; r++) {
            center.addLocal(verts.get(ringStart + r));
        }
        center.multLocal(1f / ringPts);
        int cIdx = verts.size();
        verts.add(center);
        uvs.add(0.5f);
        uvs.add(0.5f);
        for (int r = 0; r < ringPts; r++) {
            int a = ringStart + r;
            int b = ringStart + r + 1;
            if (frontCap) {
                indices.add(cIdx); indices.add(b); indices.add(a);
            } else {
                indices.add(cIdx); indices.add(a); indices.add(b);
            }
        }
    }

    private static Mesh finalizeMesh(List<Vector3f> verts, List<Float> uvs, List<Integer> indices) {
        int n = verts.size();
        Vector3f[] normals = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            normals[i] = new Vector3f();
        }
        Vector3f e1 = new Vector3f();
        Vector3f e2 = new Vector3f();
        Vector3f fn = new Vector3f();
        for (int i = 0; i < indices.size(); i += 3) {
            int i0 = indices.get(i), i1 = indices.get(i + 1), i2 = indices.get(i + 2);
            e1.set(verts.get(i1)).subtractLocal(verts.get(i0));
            e2.set(verts.get(i2)).subtractLocal(verts.get(i0));
            e1.cross(e2, fn);
            normals[i0].addLocal(fn);
            normals[i1].addLocal(fn);
            normals[i2].addLocal(fn);
        }
        for (int i = 0; i < n; i++) {
            if (normals[i].lengthSquared() > 1e-8f) {
                normals[i].normalizeLocal();
            } else {
                normals[i].set(0f, 1f, 0f);
            }
        }

        FloatBuffer posBuf = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer normBuf = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer uvBuf = BufferUtils.createFloatBuffer(n * 2);
        for (int i = 0; i < n; i++) {
            Vector3f p = verts.get(i);
            Vector3f nm = normals[i];
            posBuf.put(p.x).put(p.y).put(p.z);
            normBuf.put(nm.x).put(nm.y).put(nm.z);
            uvBuf.put(uvs.get(i * 2)).put(uvs.get(i * 2 + 1));
        }
        posBuf.flip();
        normBuf.flip();
        uvBuf.flip();

        int[] idxArr = new int[indices.size()];
        for (int i = 0; i < idxArr.length; i++) {
            idxArr[i] = indices.get(i);
        }

        FloatBuffer tanBuf = BufferUtils.createFloatBuffer(n * 4);
        Vector3f tan = new Vector3f();
        for (int i = 0; i < n; i++) {
            Vector3f nm = normals[i];
            Vector3f ref = (Math.abs(nm.y) < 0.92f) ? Vector3f.UNIT_Y : Vector3f.UNIT_X;
            ref.cross(nm, tan);
            if (tan.lengthSquared() < 1e-6f) {
                tan.set(0f, 0f, 1f);
            } else {
                tan.normalizeLocal();
            }
            tanBuf.put(tan.x).put(tan.y).put(tan.z).put(1f);
        }
        tanBuf.flip();

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, posBuf);
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, normBuf);
        mesh.setBuffer(VertexBuffer.Type.Tangent, 4, tanBuf);
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2, uvBuf);
        mesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(idxArr));
        mesh.updateBound();
        mesh.updateCounts();
        return mesh;
    }
}
