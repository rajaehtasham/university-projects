package com.irontitan.jme.character;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds a complete, full-scalp 3D athletic ponytail hairstyle directly contoured to the female
 * head mesh using spatially-welded boundary detection (eliminating UV symmetry seam slits),
 * thick sculpted crown hair volume, an elastic hair tie, and a flowing cascading 3D ponytail.
 */
public final class HairMeshBuilder {

    private HairMeshBuilder() {
    }

    public static Node buildAthleticPonytail(Mesh femaleBodyMesh, Material hairMat, Material hairTieMat) {
        Node root = new Node("Hair_AthleticPonytail");

        // 1. Spatially-welded full-volume contoured scalp hair cap (100% full crown/top/side/back coverage)
        Mesh scalpMesh = buildContouredScalpCap(femaleBodyMesh);
        if (scalpMesh != null) {
            Geometry scalpGeo = new Geometry("PonytailScalpCap", scalpMesh);
            scalpGeo.setMaterial(hairMat);
            scalpGeo.setShadowMode(ShadowMode.Off);
            root.attachChild(scalpGeo);
        }

        // Anchor cleanly nestled at upper-back crown
        Vector3f tieAnchor = new Vector3f(0f, 1.706f, -0.105f);

        // 2. Compact sculpted elastic hair tie
        Mesh tieMesh = buildHairTieRing(tieAnchor, 0.026f, 0.0085f);
        Geometry tieGeo = new Geometry("PonytailTie", tieMesh);
        tieGeo.setMaterial(hairTieMat);
        tieGeo.setShadowMode(ShadowMode.Off);
        root.attachChild(tieGeo);

        // 3. Flowing cascading multi-strand 3D ponytail (auto-verified outward normals)
        Mesh tailMesh = buildCascadingPonytailStrands(tieAnchor);
        Geometry tailGeo = new Geometry("PonytailStrands", tailMesh);
        tailGeo.setMaterial(hairMat);
        tailGeo.setShadowMode(ShadowMode.Off);
        root.attachChild(tailGeo);

        return root;
    }

    private static Mesh buildContouredScalpCap(Mesh bodyMesh) {
        if (bodyMesh == null) {
            return null;
        }
        VertexBuffer posVb = bodyMesh.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer normVb = bodyMesh.getBuffer(VertexBuffer.Type.Normal);
        IndexBuffer idxBuf = bodyMesh.getIndexBuffer();
        if (posVb == null || normVb == null || idxBuf == null) {
            return null;
        }

        FloatBuffer srcPos = (FloatBuffer) posVb.getDataReadOnly();
        FloatBuffer srcNorm = (FloatBuffer) normVb.getDataReadOnly();

        List<Vector3f> verts = new ArrayList<>();
        List<Vector3f> origVerts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();
        Map<Integer, Integer> oldToNew = new HashMap<>();

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            float cx = (srcPos.get(i0 * 3) + srcPos.get(i1 * 3) + srcPos.get(i2 * 3)) / 3f;
            float cy = (srcPos.get(i0 * 3 + 1) + srcPos.get(i1 * 3 + 1) + srcPos.get(i2 * 3 + 1)) / 3f;
            float cz = (srcPos.get(i0 * 3 + 2) + srcPos.get(i1 * 3 + 2) + srcPos.get(i2 * 3 + 2)) / 3f;

            if (cy >= hairlineHeight(cx, cz)) {
                indices.add(mapScalpVert(i0, oldToNew, srcPos, srcNorm, origVerts, verts, uvs));
                indices.add(mapScalpVert(i1, oldToNew, srcPos, srcNorm, origVerts, verts, uvs));
                indices.add(mapScalpVert(i2, oldToNew, srcPos, srcNorm, origVerts, verts, uvs));
            }
        }

        if (indices.isEmpty()) {
            return null;
        }

        // Spatial welding by 3D position so the x=0 UV symmetry seam is NEVER treated as an open hairline boundary!
        Map<Long, Integer> spatialToGroup = new HashMap<>();
        int[] vertGroup = new int[verts.size()];
        int nextGroup = 0;
        for (int i = 0; i < origVerts.size(); i++) {
            long sk = spatialKey(origVerts.get(i));
            Integer g = spatialToGroup.get(sk);
            if (g == null) {
                g = nextGroup++;
                spatialToGroup.put(sk, g);
            }
            vertGroup[i] = g;
        }

        Map<Long, Integer> edgeCounts = new HashMap<>();
        for (int i = 0; i < indices.size(); i += 3) {
            int ga = vertGroup[indices.get(i)];
            int gb = vertGroup[indices.get(i + 1)];
            int gc = vertGroup[indices.get(i + 2)];
            incEdge(edgeCounts, ga, gb);
            incEdge(edgeCounts, gb, gc);
            incEdge(edgeCounts, gc, ga);
        }

        boolean[] isBoundaryGroup = new boolean[nextGroup];
        for (int i = 0; i < indices.size(); i += 3) {
            int ga = vertGroup[indices.get(i)];
            int gb = vertGroup[indices.get(i + 1)];
            int gc = vertGroup[indices.get(i + 2)];
            if (edgeCounts.getOrDefault(edgeKey(ga, gb), 0) == 1) { isBoundaryGroup[ga] = true; isBoundaryGroup[gb] = true; }
            if (edgeCounts.getOrDefault(edgeKey(gb, gc), 0) == 1) { isBoundaryGroup[gb] = true; isBoundaryGroup[gc] = true; }
            if (edgeCounts.getOrDefault(edgeKey(gc, ga), 0) == 1) { isBoundaryGroup[gc] = true; isBoundaryGroup[ga] = true; }
        }

        // Snap ONLY true outer hairline boundary vertices smoothly onto hairlineHeight(x, z)
        for (int i = 0; i < verts.size(); i++) {
            if (isBoundaryGroup[vertGroup[i]]) {
                Vector3f p = verts.get(i);
                Vector3f orig = origVerts.get(i);
                p.y = hairlineHeight(orig.x, orig.z);
                p.x = FastMath.interpolateLinear(0.32f, p.x, orig.x);
                p.z = FastMath.interpolateLinear(0.32f, p.z, orig.z);
            }
        }

        return finalizeMesh(verts, uvs, indices, true);
    }

    /** Smooth continuous natural feminine hairline safely above eyebrows (eyebrows maxY = 1.687). */
    private static float hairlineHeight(float x, float z) {
        float absX = Math.abs(x);
        if (z > 0.032f) {
            float t = FastMath.clamp(absX / 0.075f, 0f, 1f);
            return 1.700f - 0.022f * (t * t);
        }
        if (z > -0.028f) {
            float t = (0.032f - z) / 0.060f;
            float smooth = t * t * (3f - 2f * t);
            return FastMath.interpolateLinear(smooth, 1.678f, 1.612f);
        }
        float t = FastMath.clamp(absX / 0.070f, 0f, 1f);
        return 1.568f + 0.044f * (t * t);
    }

    private static int mapScalpVert(int oi, Map<Integer, Integer> oldToNew,
                                    FloatBuffer srcPos, FloatBuffer srcNorm,
                                    List<Vector3f> origVerts, List<Vector3f> verts, List<Float> uvs) {
        Integer mapped = oldToNew.get(oi);
        if (mapped != null) {
            return mapped;
        }
        float x = srcPos.get(oi * 3);
        float y = srcPos.get(oi * 3 + 1);
        float z = srcPos.get(oi * 3 + 2);
        Vector3f orig = new Vector3f(x, y, z);
        Vector3f n = new Vector3f(srcNorm.get(oi * 3), srcNorm.get(oi * 3 + 1), srcNorm.get(oi * 3 + 2)).normalizeLocal();

        // Rich full scalp hair volume (+8mm hairline feathering up to +18mm full crown volume)
        float topFactor = FastMath.clamp((y - 1.60f) / 0.15f, 0f, 1f);
        float frontTaper = (z > 0.035f) ? FastMath.clamp((y - 1.688f) / 0.055f, 0.45f, 1f) : 1.0f;
        float volume = (0.0085f + 0.0110f * topFactor) * frontTaper;

        float azimuth = FastMath.atan2(x, z + 0.02f);
        float ridge = FastMath.sin(azimuth * 18f) * 0.0014f * topFactor;

        Vector3f out = orig.add(n.mult(volume + ridge));
        out.y += 0.007f * topFactor;

        int ni = verts.size();
        origVerts.add(orig);
        verts.add(out);
        float u = (azimuth / FastMath.TWO_PI) + 0.5f;
        float v = FastMath.clamp((z + 0.12f) / 0.22f, 0f, 1f);
        uvs.add(u * 2.0f);
        uvs.add(v * 2.0f);

        oldToNew.put(oi, ni);
        return ni;
    }

    private static Mesh buildHairTieRing(Vector3f center, float majorR, float minorR) {
        int uSegs = 16;
        int vSegs = 10;
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        Vector3f axis = new Vector3f(0f, 0.48f, -0.877f).normalizeLocal();
        Vector3f right = Vector3f.UNIT_X;
        Vector3f up = axis.cross(right).normalizeLocal();

        for (int i = 0; i <= uSegs; i++) {
            float u = (i / (float) uSegs) * FastMath.TWO_PI;
            Vector3f radial = right.mult(FastMath.cos(u)).addLocal(up.mult(FastMath.sin(u)));
            Vector3f ringCenter = center.add(radial.mult(majorR));
            for (int j = 0; j <= vSegs; j++) {
                float v = (j / (float) vSegs) * FastMath.TWO_PI;
                Vector3f p = ringCenter.add(radial.mult(FastMath.cos(v) * minorR))
                        .addLocal(axis.mult(FastMath.sin(v) * minorR));
                verts.add(p);
                uvs.add(i / (float) uSegs);
                uvs.add(j / (float) vSegs);
            }
        }

        int stride = vSegs + 1;
        for (int i = 0; i < uSegs; i++) {
            for (int j = 0; j < vSegs; j++) {
                int i0 = i * stride + j;
                int i1 = i0 + 1;
                int i2 = i0 + stride;
                int i3 = i2 + 1;
                indices.add(i0); indices.add(i2); indices.add(i1);
                indices.add(i1); indices.add(i2); indices.add(i3);
            }
        }
        return finalizeMesh(verts, uvs, indices, false);
    }

    private static Mesh buildCascadingPonytailStrands(Vector3f anchor) {
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        Vector3f[] mainPath = {
                anchor.clone(),
                anchor.add(0f, 0.020f, -0.042f),
                anchor.add(0f, -0.010f, -0.084f),
                anchor.add(0f, -0.075f, -0.106f),
                anchor.add(0f, -0.155f, -0.110f),
                anchor.add(0f, -0.235f, -0.100f),
                anchor.add(0f, -0.302f, -0.088f)
        };
        float[] mainRadii = {0.023f, 0.040f, 0.046f, 0.042f, 0.034f, 0.022f, 0.005f};
        addTaperedStrandTube(verts, uvs, indices, mainPath, mainRadii, 12);

        float[][] lockOffsets = {
                {-0.020f, 0.008f, -0.010f, -0.014f},
                { 0.020f, 0.008f, -0.010f,  0.014f},
                {-0.014f, -0.005f, -0.016f, -0.008f},
                { 0.014f, -0.005f, -0.016f,  0.008f}
        };
        for (float[] off : lockOffsets) {
            Vector3f[] lockPath = new Vector3f[mainPath.length];
            float[] lockRadii = {0.012f, 0.020f, 0.022f, 0.019f, 0.015f, 0.010f, 0.003f};
            for (int k = 0; k < mainPath.length; k++) {
                float t = k / (float) (mainPath.length - 1);
                float wave = FastMath.sin(t * FastMath.PI * 1.3f) * off[3];
                float spread = FastMath.sin(t * FastMath.PI);
                lockPath[k] = mainPath[k].add(
                        off[0] * spread + wave,
                        off[1] * spread,
                        off[2] * spread
                );
            }
            addTaperedStrandTube(verts, uvs, indices, lockPath, lockRadii, 8);
        }

        return finalizeMesh(verts, uvs, indices, false);
    }

    private static void addTaperedStrandTube(List<Vector3f> verts, List<Float> uvs, List<Integer> indices,
                                             Vector3f[] path, float[] radii, int ringPts) {
        int baseVert = verts.size();
        int stations = path.length;
        Vector3f tangent = new Vector3f();
        Vector3f right = new Vector3f();
        Vector3f up = new Vector3f();

        for (int s = 0; s < stations; s++) {
            if (s == 0) {
                tangent.set(path[1]).subtractLocal(path[0]);
            } else if (s == stations - 1) {
                tangent.set(path[s]).subtractLocal(path[s - 1]);
            } else {
                tangent.set(path[s + 1]).subtractLocal(path[s - 1]);
            }
            tangent.normalizeLocal();

            Vector3f ref = Math.abs(tangent.x) < 0.9f ? Vector3f.UNIT_X : Vector3f.UNIT_Y;
            tangent.cross(ref, up).normalizeLocal();
            up.cross(tangent, right).normalizeLocal();

            float r = radii[s];
            float vCoord = s / (float) (stations - 1);
            for (int j = 0; j <= ringPts; j++) {
                float uCoord = j / (float) ringPts;
                float a = uCoord * FastMath.TWO_PI;
                float flute = 1.0f + 0.08f * FastMath.sin(a * 5f + s * 0.5f);
                Vector3f offset = right.mult(FastMath.cos(a) * r * flute)
                        .addLocal(up.mult(FastMath.sin(a) * r * 0.85f * flute));
                verts.add(path[s].add(offset));
                uvs.add(uCoord * 2.0f);
                uvs.add(vCoord * 2.5f);
            }
        }

        int stride = ringPts + 1;
        Vector3f e1 = new Vector3f(), e2 = new Vector3f(), fn = new Vector3f(), radial = new Vector3f();
        for (int s = 0; s < stations - 1; s++) {
            Vector3f midCenter = path[s].add(path[s + 1]).multLocal(0.5f);
            for (int j = 0; j < ringPts; j++) {
                int i0 = baseVert + s * stride + j;
                int i1 = i0 + 1;
                int i2 = i0 + stride;
                int i3 = i2 + 1;
                e1.set(verts.get(i1)).subtractLocal(verts.get(i0));
                e2.set(verts.get(i2)).subtractLocal(verts.get(i0));
                e1.cross(e2, fn);
                radial.set(verts.get(i0)).subtractLocal(midCenter);
                if (fn.dot(radial) >= 0f) {
                    indices.add(i0); indices.add(i1); indices.add(i2);
                    indices.add(i1); indices.add(i3); indices.add(i2);
                } else {
                    indices.add(i0); indices.add(i2); indices.add(i1);
                    indices.add(i1); indices.add(i2); indices.add(i3);
                }
            }
        }
    }

    private static long spatialKey(Vector3f v) {
        long ix = Math.round(v.x * 2000.0);
        long iy = Math.round(v.y * 2000.0);
        long iz = Math.round(v.z * 2000.0);
        return ((ix & 0x1FFFFFL) << 42) | ((iy & 0x1FFFFFL) << 21) | (iz & 0x1FFFFFL);
    }

    private static long edgeKey(int a, int b) {
        int lo = Math.min(a, b), hi = Math.max(a, b);
        return (((long) lo) << 32) | (hi & 0xFFFFFFFFL);
    }

    private static void incEdge(Map<Long, Integer> map, int a, int b) {
        long k = edgeKey(a, b);
        map.put(k, map.getOrDefault(k, 0) + 1);
    }

    private static Mesh finalizeMesh(List<Vector3f> verts, List<Float> uvs, List<Integer> indices, boolean weldNormals) {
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
        if (weldNormals) {
            Map<Long, Vector3f> welded = new HashMap<>();
            for (int i = 0; i < n; i++) {
                welded.computeIfAbsent(spatialKey(verts.get(i)), k -> new Vector3f()).addLocal(normals[i]);
            }
            for (int i = 0; i < n; i++) {
                Vector3f wn = welded.get(spatialKey(verts.get(i)));
                if (wn != null && wn.lengthSquared() > 1e-8f) {
                    normals[i].set(wn).normalizeLocal();
                } else {
                    normals[i].set(0f, 1f, 0f);
                }
            }
        } else {
            for (int i = 0; i < n; i++) {
                if (normals[i].lengthSquared() > 1e-8f) {
                    normals[i].normalizeLocal();
                } else {
                    normals[i].set(0f, 1f, 0f);
                }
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
            Vector3f ref = (Math.abs(nm.y) < 0.92f) ? Vector3f.UNIT_Y : Vector3f.UNIT_Z;
            ref.cross(nm, tan);
            if (tan.lengthSquared() < 1e-6f) {
                tan.set(1f, 0f, 0f);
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
