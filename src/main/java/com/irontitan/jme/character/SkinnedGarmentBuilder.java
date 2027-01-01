package com.irontitan.jme.character;

import com.irontitan.jme.character.CharacterAppearance.BodyType;
import com.irontitan.jme.character.CharacterAppearance.LowerGarment;
import com.irontitan.jme.character.CharacterAppearance.UpperGarment;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.util.BufferUtils;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Phase 7 Precision-Clipped GPU-Skinned 3D Sportswear Builder.
 * Replaces coarse triangle-centroid selection with exact Sutherland-Hodgman analytical edge
 * clipping along smooth curved necklines, armholes, sleeve cuffs, waist hems, and ankle cuffs,
 * interpolating Position, Normal, and blended Bone Weights cleanly across every cut edge.
 * Eliminates all sawtooth neckline triangles and guarantees upper garments drape cleanly
 * outside lower waistbands with zero skin or trouser bleed-through.
 */
public final class SkinnedGarmentBuilder {

    @FunctionalInterface
    private interface SignedBoundary {
        /** Returns >= 0 inside the garment, < 0 outside the garment. */
        float eval(float x, float y, float z);
    }

    private static final class ClipVert {
        final Vector3f pos;
        final Vector3f norm;
        final int[] boneIdx;
        final float[] boneWt;

        ClipVert(Vector3f pos, Vector3f norm, int[] boneIdx, float[] boneWt) {
            this.pos = pos;
            this.norm = norm;
            this.boneIdx = boneIdx;
            this.boneWt = boneWt;
        }
    }

    private SkinnedGarmentBuilder() {
    }

    public static Mesh createTuckedFootBodyMesh(Mesh source) {
        Mesh clone = source.deepClone();
        VertexBuffer posVb = clone.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer bindPosVb = clone.getBuffer(VertexBuffer.Type.BindPosePosition);
        if (posVb == null) {
            return clone;
        }
        FloatBuffer pos = (FloatBuffer) posVb.getData();
        FloatBuffer bindPos = bindPosVb != null ? (FloatBuffer) bindPosVb.getData() : null;
        int vertCount = clone.getVertexCount();

        Vector3f centerL = new Vector3f();
        Vector3f centerR = new Vector3f();
        int countL = 0, countR = 0;
        for (int i = 0; i < vertCount; i++) {
            float x = pos.get(i * 3);
            float y = pos.get(i * 3 + 1);
            float z = pos.get(i * 3 + 2);
            if (y < 0.095f) {
                if (x >= 0f) {
                    centerL.addLocal(x, y, z);
                    countL++;
                } else {
                    centerR.addLocal(x, y, z);
                    countR++;
                }
            }
        }
        if (countL > 0) centerL.multLocal(1f / countL);
        if (countR > 0) centerR.multLocal(1f / countR);

        for (int i = 0; i < vertCount; i++) {
            float x = pos.get(i * 3);
            float y = pos.get(i * 3 + 1);
            float z = pos.get(i * 3 + 2);
            if (y < 0.092f) {
                float blend = FastMath.clamp((0.092f - y) / 0.045f, 0f, 1f);
                Vector3f c = (x >= 0f) ? centerL : centerR;
                float tuck = 0.30f * blend;
                float nx = FastMath.interpolateLinear(tuck, x, c.x);
                float ny = FastMath.interpolateLinear(tuck * 0.50f, y, Math.max(0.036f, c.y));
                float nz = FastMath.interpolateLinear(tuck * 0.85f, z, c.z - 0.015f);
                pos.put(i * 3, nx);
                pos.put(i * 3 + 1, ny);
                pos.put(i * 3 + 2, nz);
                if (bindPos != null) {
                    bindPos.put(i * 3, nx);
                    bindPos.put(i * 3 + 1, ny);
                    bindPos.put(i * 3 + 2, nz);
                }
            }
        }
        posVb.updateData(pos);
        if (bindPosVb != null && bindPos != null) {
            bindPosVb.updateData(bindPos);
        }
        clone.updateBound();
        return clone;
    }

    public static Mesh buildUpperGarmentMesh(Mesh source, BodyType bodyType, UpperGarment style) {
        boolean isFemale = (bodyType == BodyType.FEMALE);
        float waistY = isFemale ? 0.885f : 0.905f;
        float collarY = isFemale ? 1.430f : 1.490f;
        boolean isJacket = (style == UpperGarment.TRACKSUIT_JACKET);
        boolean isTank = (style == UpperGarment.ATHLETIC_TANK);

        float sleeveX = switch (style) {
            case TRACKSUIT_JACKET -> isFemale ? 0.585f : 0.660f;
            case COMPRESSION_TOP -> isFemale ? 0.540f : 0.605f;
            case FITTED_TSHIRT -> isFemale ? 0.355f : 0.430f;
            case ATHLETIC_TANK -> isFemale ? 0.178f : 0.200f;
        };

        float baseOffset = switch (style) {
            case TRACKSUIT_JACKET -> 0.0125f;
            case FITTED_TSHIRT -> 0.0085f;
            case COMPRESSION_TOP -> 0.0062f;
            case ATHLETIC_TANK -> 0.0072f;
        };
        int smoothPasses = switch (style) {
            case TRACKSUIT_JACKET -> 4;
            case FITTED_TSHIRT -> 2;
            case COMPRESSION_TOP, ATHLETIC_TANK -> 1;
        };

        // Smooth analytical signed-distance clipping boundaries (ZERO jagged sawtooth triangles!)
        List<SignedBoundary> boundaries = new ArrayList<>();
        // 1. Clean horizontal waist hem
        boundaries.add((x, y, z) -> y - waistY);
        // 2. Smooth tailored curved neckline across full chest, clavicle, and nape
        boundaries.add((x, y, z) -> smoothUpperNeckLimitY(x, z, collarY, isFemale, isJacket, isTank) - y);
        // 3. Smooth left & right sleeve cuffs or sculpted athletic tank armholes
        if (isTank) {
            float armBaseX = isFemale ? 0.145f : 0.168f;
            float shoulderTopY = isFemale ? 1.38f : 1.44f;
            float armpitY = isFemale ? 1.24f : 1.28f;
            // Curved athletic tank armhole: wider over ribcage/lat, sleek strap over deltoid top
            boundaries.add((x, y, z) -> {
                float t = FastMath.clamp((y - armpitY) / Math.max(0.05f, shoulderTopY - armpitY), 0f, 1f);
                float smoothT = t * t * (3f - 2f * t);
                float frontScoop = (z > 0.01f) ? 0.014f * FastMath.sin(smoothT * FastMath.PI) : 0.006f;
                float limitX = FastMath.interpolateLinear(smoothT, armBaseX + 0.032f, armBaseX - 0.018f) - frontScoop;
                return limitX - Math.abs(x);
            });
        } else {
            boundaries.add((x, y, z) -> sleeveX - x);
            boundaries.add((x, y, z) -> sleeveX + x);
        }

        return extractClippedAndSculptedGarment(source, boundaries, true, isFemale, waistY, collarY,
                baseOffset, smoothPasses, isJacket, sleeveX);
    }

    public static Mesh buildLowerGarmentMesh(Mesh source, BodyType bodyType, LowerGarment style) {
        boolean isFemale = (bodyType == BodyType.FEMALE);
        float waistY = isFemale ? 0.960f : 0.980f;
        float bottomMinY = (style == LowerGarment.TRAINING_SHORTS) ? 0.485f : 0.088f;

        float baseOffset = switch (style) {
            case TRACKSUIT_TROUSERS -> 0.0092f;
            case ATHLETIC_JOGGERS -> 0.0076f;
            case TRAINING_SHORTS -> 0.0072f;
            case ATHLETIC_LEGGINGS -> 0.0042f;
        };
        int smoothPasses = switch (style) {
            case TRACKSUIT_TROUSERS -> 4;
            case ATHLETIC_JOGGERS, TRAINING_SHORTS -> 2;
            case ATHLETIC_LEGGINGS -> 1;
        };

        List<SignedBoundary> boundaries = List.of(
                (x, y, z) -> y - bottomMinY,
                (x, y, z) -> waistY - y
        );
        return extractClippedAndSculptedGarment(source, boundaries, false, isFemale, bottomMinY, waistY,
                baseOffset, smoothPasses, false, 0f);
    }

    /**
     * Smooth C1 continuous neckline height profile across ALL x and z so every crew neck,
     * athletic scoop tank, and tracksuit standing collar clips along a crisp oval curve.
     */
    private static float smoothUpperNeckLimitY(float x, float z, float collarY,
                                               boolean isFemale, boolean isJacket, boolean isTank) {
        float absX = Math.abs(x);
        // Smooth transition from front (z > 0) to back (z < 0) around z = 0
        float frontMix = FastMath.clamp((z + 0.035f) / 0.075f, 0f, 1f);
        frontMix = frontMix * frontMix * (3f - 2f * frontMix);

        float neckHalfW = isJacket ? 0.074f : (isTank ? (isFemale ? 0.098f : 0.106f) : (isFemale ? 0.092f : 0.086f));
        float frontDip = isJacket ? 0.012f : (isTank ? (isFemale ? 0.068f : 0.072f) : (isFemale ? 0.044f : 0.032f));
        float backLift = isJacket ? 0.022f : 0.024f;

        if (absX < neckHalfW) {
            float u = absX / neckHalfW;
            // Smooth circular/elliptical neckline scoop curve (C1 continuous at u = 0 and u = 1)
            float curve = 1.0f - FastMath.sqrt(Math.max(0f, 1.0f - u * u));
            float frontCurveY = (collarY - frontDip) + (frontDip + 0.030f) * curve;
            float backCurveY = (collarY + backLift) + 0.018f * (u * u);
            return FastMath.interpolateLinear(frontMix, backCurveY, frontCurveY);
        }
        // Smoothly rises well above shoulders/trapezius outside neck opening
        float extra = Math.min(0.14f, (absX - neckHalfW) * 1.15f);
        return collarY + 0.036f + extra;
    }

    private static Mesh extractClippedAndSculptedGarment(Mesh source,
                                                         List<SignedBoundary> boundaries,
                                                         boolean isUpper,
                                                         boolean isFemale,
                                                         float minY,
                                                         float maxY,
                                                         float baseOffset,
                                                         int smoothPasses,
                                                         boolean addStandingCollar,
                                                         float sleeveX) {
        VertexBuffer posVb = source.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer normVb = source.getBuffer(VertexBuffer.Type.Normal);
        VertexBuffer boneIdxVb = source.getBuffer(VertexBuffer.Type.BoneIndex);
        VertexBuffer boneWtVb = source.getBuffer(VertexBuffer.Type.BoneWeight);
        IndexBuffer idxBuf = source.getIndexBuffer();

        if (posVb == null || normVb == null || idxBuf == null || boneIdxVb == null || boneWtVb == null) {
            return null;
        }

        FloatBuffer srcPos = (FloatBuffer) posVb.getDataReadOnly();
        FloatBuffer srcNorm = (FloatBuffer) normVb.getDataReadOnly();
        FloatBuffer srcWt = (FloatBuffer) boneWtVb.getDataReadOnly();
        Buffer srcBoneIdxData = boneIdxVb.getDataReadOnly();
        VertexBuffer.Format boneIdxFmt = boneIdxVb.getFormat();
        int boneComponents = boneIdxVb.getNumComponents();
        int weightComponents = boneWtVb.getNumComponents();

        int srcVertCount = source.getVertexCount();
        ClipVert[] srcVerts = new ClipVert[srcVertCount];
        for (int i = 0; i < srcVertCount; i++) {
            Vector3f p = new Vector3f(srcPos.get(i * 3), srcPos.get(i * 3 + 1), srcPos.get(i * 3 + 2));
            Vector3f n = new Vector3f(srcNorm.get(i * 3), srcNorm.get(i * 3 + 1), srcNorm.get(i * 3 + 2)).normalizeLocal();
            int[] bi = new int[boneComponents];
            for (int k = 0; k < boneComponents; k++) {
                bi[k] = readBoneIndex(srcBoneIdxData, boneIdxFmt, i * boneComponents + k);
            }
            float[] bw = new float[weightComponents];
            for (int k = 0; k < weightComponents; k++) {
                bw[k] = srcWt.get(i * weightComponents + k);
            }
            srcVerts[i] = new ClipVert(p, n, bi, bw);
        }

        // 1. Exact Sutherland-Hodgman analytical clipping of every triangle against all garment boundaries!
        List<Vector3f> origPositions = new ArrayList<>(4096);
        List<Vector3f> origNormals = new ArrayList<>(4096);
        List<int[]> boneIndices = new ArrayList<>(4096);
        List<float[]> boneWeights = new ArrayList<>(4096);
        List<Integer> newIndices = new ArrayList<>(12000);
        Map<Long, Integer> weldedClipVerts = new HashMap<>(4096);

        List<ClipVert> polyA = new ArrayList<>(8);
        List<ClipVert> polyB = new ArrayList<>(8);

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            polyA.clear();
            polyA.add(srcVerts[i0]);
            polyA.add(srcVerts[i1]);
            polyA.add(srcVerts[i2]);

            for (SignedBoundary boundary : boundaries) {
                polyB.clear();
                int count = polyA.size();
                if (count < 3) {
                    break;
                }
                for (int e = 0; e < count; e++) {
                    ClipVert a = polyA.get(e);
                    ClipVert b = polyA.get((e + 1) % count);
                    float da = boundary.eval(a.pos.x, a.pos.y, a.pos.z);
                    float db = boundary.eval(b.pos.x, b.pos.y, b.pos.z);
                    boolean aIn = (da >= -1e-5f);
                    boolean bIn = (db >= -1e-5f);

                    if (aIn && bIn) {
                        polyB.add(b);
                    } else if (aIn) {
                        float frac = FastMath.clamp(da / (da - db), 0.001f, 0.999f);
                        polyB.add(interpolateClipVert(a, b, frac, boneComponents, weightComponents));
                    } else if (bIn) {
                        float frac = FastMath.clamp(da / (da - db), 0.001f, 0.999f);
                        polyB.add(interpolateClipVert(a, b, frac, boneComponents, weightComponents));
                        polyB.add(b);
                    }
                }
                List<ClipVert> tmp = polyA;
                polyA = polyB;
                polyB = tmp;
            }

            if (polyA.size() < 3) {
                continue;
            }
            int v0 = registerClipVert(polyA.get(0), weldedClipVerts, origPositions, origNormals, boneIndices, boneWeights);
            for (int k = 1; k < polyA.size() - 1; k++) {
                int v1 = registerClipVert(polyA.get(k), weldedClipVerts, origPositions, origNormals, boneIndices, boneWeights);
                int v2 = registerClipVert(polyA.get(k + 1), weldedClipVerts, origPositions, origNormals, boneIndices, boneWeights);
                if (v0 != v1 && v1 != v2 && v2 != v0) {
                    newIndices.add(v0);
                    newIndices.add(v1);
                    newIndices.add(v2);
                }
            }
        }

        if (newIndices.isEmpty()) {
            return null;
        }

        int baseVertCount = origPositions.size();
        List<Vector3f> positions = new ArrayList<>(baseVertCount);

        // 2. Sculpt outward garment thickness + generous waist-overlap clearance so upper shirts NEVER clip leggings/trousers!
        float overlapTopY = isFemale ? 1.00f : 1.02f;
        for (int i = 0; i < baseVertCount; i++) {
            Vector3f p = origPositions.get(i);
            Vector3f n = origNormals.get(i);
            float localOffset = baseOffset;

            if (isUpper) {
                // Guarantee clean drape OUTSIDE waistband of trousers/leggings (prevents dark waist clipping holes!)
                if (p.y < overlapTopY) {
                    float hipT = FastMath.clamp((overlapTopY - p.y) / Math.max(0.05f, overlapTopY - minY), 0f, 1f);
                    float minOverPants = addStandingCollar ? 0.0175f : 0.0145f;
                    localOffset = Math.max(localOffset, FastMath.interpolateLinear(hipT, localOffset, minOverPants));
                }
                if (addStandingCollar) {
                    if (p.y < minY + 0.34f && Math.abs(p.x) < 0.24f) {
                        localOffset = Math.max(localOffset, baseOffset * 1.40f);
                    } else if (Math.abs(p.x) > 0.22f) {
                        float armT = FastMath.clamp((Math.abs(p.x) - 0.22f) / Math.max(0.1f, sleeveX - 0.22f), 0f, 1f);
                        localOffset *= (1.14f - 0.26f * armT);
                    }
                }
            } else {
                // Keep lower waistband snug under upper shirt hem while giving natural trouser drape on thighs/calves
                float legT = FastMath.clamp((p.y - minY) / Math.max(0.1f, maxY - minY), 0f, 1f);
                if (baseOffset >= 0.007f) {
                    localOffset *= (0.76f + 0.44f * FastMath.sin(legT * FastMath.PI));
                }
                if (p.y > maxY - 0.08f) {
                    float wbT = FastMath.clamp((p.y - (maxY - 0.08f)) / 0.08f, 0f, 1f);
                    localOffset = Math.min(localOffset, FastMath.interpolateLinear(wbT, localOffset, 0.0052f));
                }
            }
            positions.add(p.add(n.mult(localOffset)));
        }

        // 3. Topology adjacency & true open boundary edge detection
        int groupCount = baseVertCount;
        @SuppressWarnings("unchecked")
        Set<Integer>[] adj = new HashSet[groupCount];
        for (int i = 0; i < groupCount; i++) {
            adj[i] = new HashSet<>();
        }
        Map<Long, Integer> edgeCount = new HashMap<>();
        List<int[]> triEdges = new ArrayList<>(newIndices.size());
        for (int i = 0; i < newIndices.size(); i += 3) {
            int a = newIndices.get(i);
            int b = newIndices.get(i + 1);
            int c = newIndices.get(i + 2);
            adj[a].add(b); adj[a].add(c);
            adj[b].add(a); adj[b].add(c);
            adj[c].add(a); adj[c].add(b);
            incrementUndirectedEdge(edgeCount, a, b);
            incrementUndirectedEdge(edgeCount, b, c);
            incrementUndirectedEdge(edgeCount, c, a);
            triEdges.add(new int[]{a, b});
            triEdges.add(new int[]{b, c});
            triEdges.add(new int[]{c, a});
        }

        boolean[] isBoundary = new boolean[groupCount];
        List<int[]> boundaryEdges = new ArrayList<>();
        for (int[] e : triEdges) {
            if (edgeCount.getOrDefault(undirectedKey(e[0], e[1]), 0) == 1) {
                isBoundary[e[0]] = true;
                isBoundary[e[1]] = true;
                boundaryEdges.add(e);
            }
        }

        // 4. Laplacian drape smoothing with strict minimum clearance (including trouser overlap clearance!)
        for (int pass = 0; pass < smoothPasses; pass++) {
            Vector3f[] nextPos = new Vector3f[groupCount];
            for (int i = 0; i < groupCount; i++) {
                Vector3f cur = positions.get(i);
                if (isBoundary[i] || adj[i].isEmpty()) {
                    nextPos[i] = cur.clone();
                    continue;
                }
                Vector3f avg = new Vector3f();
                for (int nb : adj[i]) {
                    avg.addLocal(positions.get(nb));
                }
                avg.multLocal(1f / adj[i].size());
                Vector3f smoothed = new Vector3f().interpolateLocal(cur, avg, 0.38f);

                Vector3f origP = origPositions.get(i);
                Vector3f origN = origNormals.get(i);
                float reqClearance = Math.max(0.0040f, baseOffset * 0.78f);
                if (isUpper && origP.y < overlapTopY) {
                    float hipT = FastMath.clamp((overlapTopY - origP.y) / Math.max(0.05f, overlapTopY - minY), 0f, 1f);
                    float minOverPants = addStandingCollar ? 0.0170f : 0.0140f;
                    reqClearance = Math.max(reqClearance, FastMath.interpolateLinear(hipT, reqClearance, minOverPants));
                }
                float clearance = smoothed.subtract(origP).dot(origN);
                if (clearance < reqClearance) {
                    smoothed.addLocal(origN.mult(reqClearance - clearance));
                }
                nextPos[i] = smoothed;
            }
            for (int i = 0; i < groupCount; i++) {
                positions.get(i).set(nextPos[i]);
            }
        }

        // 5. Extrude tailored 3D standing collar on tracksuit jacket + clean folded fabric thickness rims on ALL boundaries
        if (addStandingCollar) {
            Map<Integer, Integer> neckRingOuter = new HashMap<>();
            Map<Integer, Integer> neckRingInner = new HashMap<>();
            Map<Integer, Integer> hemMap = new HashMap<>();
            for (int[] e : boundaryEdges) {
                int va = e[0], vb = e[1];
                Vector3f pa = origPositions.get(va);
                Vector3f pb = origPositions.get(vb);
                boolean isNeckEdge = pa.y > (maxY - 0.05f) && pb.y > (maxY - 0.05f)
                        && Math.abs(pa.x) < 0.11f && Math.abs(pb.x) < 0.11f;
                if (isNeckEdge) {
                    int oa = getOrExtrudeCollar(va, neckRingOuter, positions, origNormals, boneIndices, boneWeights,
                            0.042f, 0.0035f);
                    int ob = getOrExtrudeCollar(vb, neckRingOuter, positions, origNormals, boneIndices, boneWeights,
                            0.042f, 0.0035f);
                    newIndices.add(va); newIndices.add(vb); newIndices.add(ob);
                    newIndices.add(va); newIndices.add(ob); newIndices.add(oa);

                    int ia = getOrExtrudeCollar(va, neckRingInner, positions, origNormals, boneIndices, boneWeights,
                            0.036f, -0.007f);
                    int ib = getOrExtrudeCollar(vb, neckRingInner, positions, origNormals, boneIndices, boneWeights,
                            0.036f, -0.007f);
                    newIndices.add(oa); newIndices.add(ob); newIndices.add(ib);
                    newIndices.add(oa); newIndices.add(ib); newIndices.add(ia);
                } else {
                    int ta = getOrExtrudeHem(va, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0065f);
                    int tb = getOrExtrudeHem(vb, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0065f);
                    newIndices.add(va); newIndices.add(vb); newIndices.add(tb);
                    newIndices.add(va); newIndices.add(tb); newIndices.add(ta);
                }
            }
        } else {
            Map<Integer, Integer> hemMap = new HashMap<>();
            for (int[] e : boundaryEdges) {
                int va = e[0], vb = e[1];
                int ta = getOrExtrudeHem(va, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0052f);
                int tb = getOrExtrudeHem(vb, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0052f);
                newIndices.add(va); newIndices.add(vb); newIndices.add(tb);
                newIndices.add(va); newIndices.add(tb); newIndices.add(ta);
            }
        }

        // 6. Recompute smooth welded vertex normals across the tailored garment shell
        Vector3f[] smoothNormals = computeSmoothNormals(positions, newIndices);

        // 7. Seam-free front/back/sleeve UV projection
        float uvMinY = minY;
        float uvMaxY = addStandingCollar ? (maxY + 0.045f) : (isUpper ? maxY + 0.07f : maxY);
        float uvSpanY = Math.max(0.1f, uvMaxY - uvMinY);

        List<Vector3f> outPosList = new ArrayList<>();
        List<Vector3f> outNormList = new ArrayList<>();
        List<float[]> outUvList = new ArrayList<>();
        List<int[]> outBiList = new ArrayList<>();
        List<float[]> outBwList = new ArrayList<>();
        List<Integer> outIdxList = new ArrayList<>();
        Map<Long, Integer> splitCache = new HashMap<>();

        for (int i = 0; i < newIndices.size(); i += 3) {
            int i0 = newIndices.get(i);
            int i1 = newIndices.get(i + 1);
            int i2 = newIndices.get(i + 2);
            Vector3f p0 = positions.get(i0), p1 = positions.get(i1), p2 = positions.get(i2);
            float avgZ = (p0.z + p1.z + p2.z) / 3f;
            float avgAbsX = (Math.abs(p0.x) + Math.abs(p1.x) + Math.abs(p2.x)) / 3f;
            int region;
            if (isUpper && avgAbsX > 0.215f) {
                region = 2;
            } else {
                region = (avgZ >= 0f) ? 0 : 1;
            }
            outIdxList.add(emitRegionVert(i0, region, isUpper, uvMinY, uvSpanY, positions, smoothNormals,
                    boneIndices, boneWeights, splitCache, outPosList, outNormList, outUvList, outBiList, outBwList));
            outIdxList.add(emitRegionVert(i1, region, isUpper, uvMinY, uvSpanY, positions, smoothNormals,
                    boneIndices, boneWeights, splitCache, outPosList, outNormList, outUvList, outBiList, outBwList));
            outIdxList.add(emitRegionVert(i2, region, isUpper, uvMinY, uvSpanY, positions, smoothNormals,
                    boneIndices, boneWeights, splitCache, outPosList, outNormList, outUvList, outBiList, outBwList));
        }

        return packSkinnedMesh(outPosList, outNormList, outUvList, outBiList, outBwList, outIdxList,
                boneIdxFmt, boneComponents, weightComponents, source.getMaxNumWeights());
    }

    private static ClipVert interpolateClipVert(ClipVert a, ClipVert b, float t, int boneComps, int weightComps) {
        Vector3f pos = new Vector3f().interpolateLocal(a.pos, b.pos, t);
        Vector3f norm = new Vector3f().interpolateLocal(a.norm, b.norm, t).normalizeLocal();

        // Merge bone influences from both endpoints and keep top boneComps weights normalized cleanly
        int[] mergedIdx = new int[boneComps * 2];
        float[] mergedWt = new float[boneComps * 2];
        int mergedCount = 0;

        float wa = 1.0f - t;
        float wb = t;
        for (int k = 0; k < Math.min(boneComps, weightComps); k++) {
            mergedCount = addBoneInfluence(mergedIdx, mergedWt, mergedCount, a.boneIdx[k], a.boneWt[k] * wa);
            mergedCount = addBoneInfluence(mergedIdx, mergedWt, mergedCount, b.boneIdx[k], b.boneWt[k] * wb);
        }

        // Select top weights descending
        int[] outIdx = new int[boneComps];
        float[] outWt = new float[weightComps];
        boolean[] used = new boolean[mergedCount];
        float sum = 0f;
        int slots = Math.min(boneComps, weightComps);
        for (int s = 0; s < slots; s++) {
            int best = -1;
            float bestW = 0f;
            for (int m = 0; m < mergedCount; m++) {
                if (!used[m] && mergedWt[m] > bestW) {
                    bestW = mergedWt[m];
                    best = m;
                }
            }
            if (best >= 0) {
                used[best] = true;
                outIdx[s] = mergedIdx[best];
                outWt[s] = bestW;
                sum += bestW;
            }
        }
        if (sum > 1e-5f) {
            for (int s = 0; s < slots; s++) {
                outWt[s] /= sum;
            }
        } else {
            outIdx[0] = a.boneIdx[0];
            outWt[0] = 1.0f;
        }
        return new ClipVert(pos, norm, outIdx, outWt);
    }

    private static int addBoneInfluence(int[] idxArr, float[] wtArr, int count, int boneId, float weight) {
        if (weight <= 1e-5f) {
            return count;
        }
        for (int i = 0; i < count; i++) {
            if (idxArr[i] == boneId) {
                wtArr[i] += weight;
                return count;
            }
        }
        if (count < idxArr.length) {
            idxArr[count] = boneId;
            wtArr[count] = weight;
            return count + 1;
        }
        return count;
    }

    private static int registerClipVert(ClipVert cv,
                                        Map<Long, Integer> weldedCache,
                                        List<Vector3f> origPositions,
                                        List<Vector3f> origNormals,
                                        List<int[]> boneIndices,
                                        List<float[]> boneWeights) {
        long key = spatialKey(cv.pos);
        Integer existing = weldedCache.get(key);
        if (existing != null) {
            return existing;
        }
        int idx = origPositions.size();
        origPositions.add(cv.pos.clone());
        origNormals.add(cv.norm.clone());
        boneIndices.add(cv.boneIdx);
        boneWeights.add(cv.boneWt);
        weldedCache.put(key, idx);
        return idx;
    }

    private static Mesh packSkinnedMesh(List<Vector3f> outPosList,
                                        List<Vector3f> outNormList,
                                        List<float[]> outUvList,
                                        List<int[]> outBiList,
                                        List<float[]> outBwList,
                                        List<Integer> outIdxList,
                                        VertexBuffer.Format boneIdxFmt,
                                        int boneComponents,
                                        int weightComponents,
                                        int sourceMaxWeights) {
        int finalVertCount = outPosList.size();
        Mesh garment = new Mesh();
        FloatBuffer outPos = BufferUtils.createFloatBuffer(finalVertCount * 3);
        FloatBuffer outBindPos = BufferUtils.createFloatBuffer(finalVertCount * 3);
        FloatBuffer outNorm = BufferUtils.createFloatBuffer(finalVertCount * 3);
        FloatBuffer outBindNorm = BufferUtils.createFloatBuffer(finalVertCount * 3);
        FloatBuffer outUv = BufferUtils.createFloatBuffer(finalVertCount * 2);
        FloatBuffer outTan = BufferUtils.createFloatBuffer(finalVertCount * 4);
        FloatBuffer outBindTan = BufferUtils.createFloatBuffer(finalVertCount * 4);

        Vector3f tan = new Vector3f();
        for (int i = 0; i < finalVertCount; i++) {
            Vector3f p = outPosList.get(i);
            Vector3f n = outNormList.get(i);
            float[] uvPair = outUvList.get(i);
            outPos.put(p.x).put(p.y).put(p.z);
            outBindPos.put(p.x).put(p.y).put(p.z);
            outNorm.put(n.x).put(n.y).put(n.z);
            outBindNorm.put(n.x).put(n.y).put(n.z);
            outUv.put(uvPair[0]).put(uvPair[1]);

            Vector3f upRef = (Math.abs(n.y) < 0.92f) ? Vector3f.UNIT_Y : Vector3f.UNIT_Z;
            upRef.cross(n, tan);
            if (tan.lengthSquared() < 1e-6f) {
                tan.set(1f, 0f, 0f);
            } else {
                tan.normalizeLocal();
            }
            outTan.put(tan.x).put(tan.y).put(tan.z).put(1f);
            outBindTan.put(tan.x).put(tan.y).put(tan.z).put(1f);
        }
        outPos.flip();
        outBindPos.flip();
        outNorm.flip();
        outBindNorm.flip();
        outUv.flip();
        outTan.flip();
        outBindTan.flip();

        garment.setBuffer(VertexBuffer.Type.Position, 3, outPos);
        garment.setBuffer(VertexBuffer.Type.BindPosePosition, 3, outBindPos);
        garment.setBuffer(VertexBuffer.Type.Normal, 3, outNorm);
        garment.setBuffer(VertexBuffer.Type.BindPoseNormal, 3, outBindNorm);
        garment.setBuffer(VertexBuffer.Type.TexCoord, 2, outUv);
        garment.setBuffer(VertexBuffer.Type.Tangent, 4, outTan);
        garment.setBuffer(VertexBuffer.Type.BindPoseTangent, 4, outBindTan);

        if (boneIdxFmt == VertexBuffer.Format.UnsignedByte || boneIdxFmt == VertexBuffer.Format.Byte) {
            ByteBuffer bb = BufferUtils.createByteBuffer(finalVertCount * boneComponents);
            ByteBuffer hwBb = BufferUtils.createByteBuffer(finalVertCount * boneComponents);
            for (int[] bi : outBiList) {
                for (int k = 0; k < boneComponents; k++) {
                    byte v = (byte) bi[k];
                    bb.put(v);
                    hwBb.put(v);
                }
            }
            bb.flip();
            hwBb.flip();
            VertexBuffer vb = new VertexBuffer(VertexBuffer.Type.BoneIndex);
            vb.setupData(VertexBuffer.Usage.CpuOnly, boneComponents, VertexBuffer.Format.UnsignedByte, bb);
            garment.setBuffer(vb);

            VertexBuffer hwVb = new VertexBuffer(VertexBuffer.Type.HWBoneIndex);
            hwVb.setupData(VertexBuffer.Usage.Static, boneComponents, VertexBuffer.Format.UnsignedByte, hwBb);
            garment.setBuffer(hwVb);
        } else {
            ShortBuffer sb = BufferUtils.createShortBuffer(finalVertCount * boneComponents);
            ShortBuffer hwSb = BufferUtils.createShortBuffer(finalVertCount * boneComponents);
            for (int[] bi : outBiList) {
                for (int k = 0; k < boneComponents; k++) {
                    short v = (short) bi[k];
                    sb.put(v);
                    hwSb.put(v);
                }
            }
            sb.flip();
            hwSb.flip();
            VertexBuffer vb = new VertexBuffer(VertexBuffer.Type.BoneIndex);
            vb.setupData(VertexBuffer.Usage.CpuOnly, boneComponents, VertexBuffer.Format.UnsignedShort, sb);
            garment.setBuffer(vb);

            VertexBuffer hwVb = new VertexBuffer(VertexBuffer.Type.HWBoneIndex);
            hwVb.setupData(VertexBuffer.Usage.Static, boneComponents, VertexBuffer.Format.UnsignedShort, hwSb);
            garment.setBuffer(hwVb);
        }

        FloatBuffer outWt = BufferUtils.createFloatBuffer(finalVertCount * weightComponents);
        FloatBuffer hwWt = BufferUtils.createFloatBuffer(finalVertCount * weightComponents);
        for (float[] bw : outBwList) {
            for (int k = 0; k < weightComponents; k++) {
                outWt.put(bw[k]);
                hwWt.put(bw[k]);
            }
        }
        outWt.flip();
        hwWt.flip();
        VertexBuffer wtVb = new VertexBuffer(VertexBuffer.Type.BoneWeight);
        wtVb.setupData(VertexBuffer.Usage.CpuOnly, weightComponents, VertexBuffer.Format.Float, outWt);
        garment.setBuffer(wtVb);

        VertexBuffer hwWtVb = new VertexBuffer(VertexBuffer.Type.HWBoneWeight);
        hwWtVb.setupData(VertexBuffer.Usage.Static, weightComponents, VertexBuffer.Format.Float, hwWt);
        garment.setBuffer(hwWtVb);

        int[] idxArray = new int[outIdxList.size()];
        for (int i = 0; i < idxArray.length; i++) {
            idxArray[i] = outIdxList.get(i);
        }
        garment.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(idxArray));
        garment.setMaxNumWeights(Math.max(1, sourceMaxWeights));

        garment.updateBound();
        garment.updateCounts();
        return garment;
    }

    private static int emitRegionVert(int srcIdx, int region, boolean isUpper, float uvMinY, float uvSpanY,
                                      List<Vector3f> positions, Vector3f[] normals,
                                      List<int[]> boneIndices, List<float[]> boneWeights,
                                      Map<Long, Integer> cache,
                                      List<Vector3f> outPos, List<Vector3f> outNorm, List<float[]> outUv,
                                      List<int[]> outBi, List<float[]> outBw) {
        long key = (((long) srcIdx) << 3) | region;
        Integer existing = cache.get(key);
        if (existing != null) {
            return existing;
        }
        Vector3f p = positions.get(srcIdx);
        float u;
        float v;
        if (isUpper && region == 2) {
            float armY = FastMath.clamp((p.y - 1.37f) / 0.14f, -1f, 1f);
            float armZ = FastMath.clamp(p.z / 0.09f, -1f, 1f);
            u = (armY >= 0.25f) ? (0.915f + armZ * 0.055f) : (0.67f + armZ * 0.04f);
            v = FastMath.clamp((Math.abs(p.x) - 0.20f) / 0.48f, 0.08f, 0.85f);
        } else if (isUpper) {
            float nx = FastMath.clamp(p.x / 0.24f, -1f, 1f);
            u = (region == 0) ? (0.25f + nx * 0.20f) : (0.67f - nx * 0.15f);
            v = FastMath.clamp((p.y - uvMinY) / uvSpanY, 0f, 1f);
        } else {
            float nx = FastMath.clamp(p.x / 0.21f, -1f, 1f);
            u = (region == 0) ? (0.25f + nx * 0.20f) : (0.75f - nx * 0.20f);
            v = FastMath.clamp((p.y - uvMinY) / uvSpanY, 0f, 1f);
        }

        int idx = outPos.size();
        outPos.add(p);
        outNorm.add(normals[srcIdx]);
        outUv.add(new float[]{u, v});
        outBi.add(boneIndices.get(srcIdx));
        outBw.add(boneWeights.get(srcIdx));
        cache.put(key, idx);
        return idx;
    }

    private static int getOrExtrudeCollar(int srcIdx, Map<Integer, Integer> cache,
                                          List<Vector3f> positions, List<Vector3f> origNormals,
                                          List<int[]> boneIndices, List<float[]> boneWeights,
                                          float liftY, float radialOffset) {
        Integer existing = cache.get(srcIdx);
        if (existing != null) {
            return existing;
        }
        Vector3f base = positions.get(srcIdx);
        Vector3f n = origNormals.get(srcIdx);
        Vector3f horiz = new Vector3f(n.x, 0f, n.z);
        if (horiz.lengthSquared() > 1e-5f) {
            horiz.normalizeLocal();
        }
        Vector3f extruded = new Vector3f(
                base.x + horiz.x * radialOffset,
                base.y + liftY,
                base.z + horiz.z * radialOffset
        );
        int idx = positions.size();
        positions.add(extruded);
        boneIndices.add(Arrays.copyOf(boneIndices.get(srcIdx), boneIndices.get(srcIdx).length));
        boneWeights.add(Arrays.copyOf(boneWeights.get(srcIdx), boneWeights.get(srcIdx).length));
        cache.put(srcIdx, idx);
        return idx;
    }

    private static int getOrExtrudeHem(int srcIdx, Map<Integer, Integer> cache,
                                       List<Vector3f> positions, List<Vector3f> origNormals,
                                       List<int[]> boneIndices, List<float[]> boneWeights,
                                       float normalOffset) {
        Integer existing = cache.get(srcIdx);
        if (existing != null) {
            return existing;
        }
        Vector3f base = positions.get(srcIdx);
        Vector3f n = origNormals.get(srcIdx);
        int idx = positions.size();
        positions.add(base.add(n.mult(normalOffset)));
        boneIndices.add(Arrays.copyOf(boneIndices.get(srcIdx), boneIndices.get(srcIdx).length));
        boneWeights.add(Arrays.copyOf(boneWeights.get(srcIdx), boneWeights.get(srcIdx).length));
        cache.put(srcIdx, idx);
        return idx;
    }

    private static Vector3f[] computeSmoothNormals(List<Vector3f> positions, List<Integer> indices) {
        int n = positions.size();
        Vector3f[] acc = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            acc[i] = new Vector3f();
        }
        Vector3f e1 = new Vector3f();
        Vector3f e2 = new Vector3f();
        Vector3f fn = new Vector3f();
        for (int i = 0; i < indices.size(); i += 3) {
            int i0 = indices.get(i), i1 = indices.get(i + 1), i2 = indices.get(i + 2);
            e1.set(positions.get(i1)).subtractLocal(positions.get(i0));
            e2.set(positions.get(i2)).subtractLocal(positions.get(i0));
            e1.cross(e2, fn);
            acc[i0].addLocal(fn);
            acc[i1].addLocal(fn);
            acc[i2].addLocal(fn);
        }
        Map<Long, Vector3f> welded = new HashMap<>();
        for (int i = 0; i < n; i++) {
            long key = spatialKey(positions.get(i));
            welded.computeIfAbsent(key, k -> new Vector3f()).addLocal(acc[i]);
        }
        for (int i = 0; i < n; i++) {
            Vector3f wn = welded.get(spatialKey(positions.get(i)));
            if (wn != null && wn.lengthSquared() > 1e-8f) {
                acc[i].set(wn).normalizeLocal();
            } else {
                acc[i].set(0f, 1f, 0f);
            }
        }
        return acc;
    }

    private static int readBoneIndex(Buffer buf, VertexBuffer.Format fmt, int pos) {
        if (buf instanceof ByteBuffer bb) {
            return bb.get(pos) & 0xFF;
        }
        if (buf instanceof ShortBuffer sb) {
            return sb.get(pos) & 0xFFFF;
        }
        return 0;
    }

    private static long spatialKey(Vector3f v) {
        long ix = Math.round(v.x * 2000.0);
        long iy = Math.round(v.y * 2000.0);
        long iz = Math.round(v.z * 2000.0);
        return ((ix & 0x1FFFFFL) << 42) | ((iy & 0x1FFFFFL) << 21) | (iz & 0x1FFFFFL);
    }

    private static long undirectedKey(int a, int b) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        return (((long) lo) << 32) | (hi & 0xFFFFFFFFL);
    }

    private static void incrementUndirectedEdge(Map<Long, Integer> map, int a, int b) {
        long key = undirectedKey(a, b);
        map.put(key, map.getOrDefault(key, 0) + 1);
    }
}
