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
 * Generates real GPU-skinned 3D clothing meshes (tracksuit jackets with 3D standing collars,
 * fitted athletic tops, tracksuit trousers, joggers/leggings) directly from the rigged base body
 * with smooth snapped hems/collars/cuffs and seam-free front/back/sleeve UV layouts.
 */
public final class SkinnedGarmentBuilder {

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
        float waistY = isFemale ? 0.90f : 0.92f;
        float collarY = isFemale ? 1.425f : 1.475f;
        float sleeveX = switch (style) {
            case TRACKSUIT_JACKET -> isFemale ? 0.585f : 0.660f;
            case COMPRESSION_TOP -> isFemale ? 0.540f : 0.605f;
            case FITTED_TSHIRT -> isFemale ? 0.355f : 0.430f;
            case ATHLETIC_TANK -> isFemale ? 0.172f : 0.192f;
        };

        float baseOffset = switch (style) {
            case TRACKSUIT_JACKET -> 0.0115f;
            case FITTED_TSHIRT -> 0.0075f;
            case COMPRESSION_TOP -> 0.0048f;
            case ATHLETIC_TANK -> 0.0055f;
        };
        int smoothPasses = switch (style) {
            case TRACKSUIT_JACKET -> 5;
            case FITTED_TSHIRT -> 2;
            case COMPRESSION_TOP, ATHLETIC_TANK -> 1;
        };
        boolean addStandingCollar = (style == UpperGarment.TRACKSUIT_JACKET);

        TriPredicate selector = (cx, cy, cz) -> {
            if (cy < waistY) {
                return false;
            }
            float absX = Math.abs(cx);
            if (absX > sleeveX) {
                return false;
            }
            float neckLimit = upperNeckLimitY(cx, cz, collarY, isFemale, addStandingCollar);
            if (cy > neckLimit) {
                return false;
            }
            return true;
        };

        return extractAndSculptGarment(source, selector, true, isFemale, waistY, collarY,
                baseOffset, smoothPasses, addStandingCollar, sleeveX);
    }

    public static Mesh buildLowerGarmentMesh(Mesh source, BodyType bodyType, LowerGarment style) {
        boolean isFemale = (bodyType == BodyType.FEMALE);
        float waistY = isFemale ? 0.965f : 0.985f;
        float bottomMinY = (style == LowerGarment.TRAINING_SHORTS) ? 0.49f : 0.088f;

        float baseOffset = switch (style) {
            case TRACKSUIT_TROUSERS -> 0.0105f;
            case ATHLETIC_JOGGERS -> 0.0085f;
            case TRAINING_SHORTS -> 0.0080f;
            case ATHLETIC_LEGGINGS -> 0.0045f;
        };
        int smoothPasses = switch (style) {
            case TRACKSUIT_TROUSERS -> 4;
            case ATHLETIC_JOGGERS, TRAINING_SHORTS -> 3;
            case ATHLETIC_LEGGINGS -> 1;
        };

        TriPredicate selector = (cx, cy, cz) -> cy >= bottomMinY && cy <= waistY;
        return extractAndSculptGarment(source, selector, false, isFemale, bottomMinY, waistY,
                baseOffset, smoothPasses, false, 0f);
    }

    private static float upperNeckLimitY(float x, float z, float collarY, boolean isFemale, boolean isJacket) {
        float absX = Math.abs(x);
        float neckWidth = isJacket ? 0.075f : 0.088f;
        if (absX < neckWidth) {
            float t = absX / neckWidth;
            if (z > 0.008f) {
                float frontDip = isJacket ? 0.012f : (isFemale ? 0.032f : 0.035f);
                return (collarY - frontDip) + (frontDip + 0.030f) * (t * t);
            } else {
                return (collarY + 0.032f) + 0.028f * (t * t);
            }
        }
        return collarY + 0.095f;
    }

    @FunctionalInterface
    private interface TriPredicate {
        boolean include(float cx, float cy, float cz);
    }

    private static Mesh extractAndSculptGarment(Mesh source,
                                                TriPredicate predicate,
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

        List<Integer> newIndices = new ArrayList<>();
        Map<Integer, Integer> oldToNew = new HashMap<>();
        List<Integer> newToOld = new ArrayList<>();

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);

            float cx = (srcPos.get(i0 * 3) + srcPos.get(i1 * 3) + srcPos.get(i2 * 3)) / 3f;
            float cy = (srcPos.get(i0 * 3 + 1) + srcPos.get(i1 * 3 + 1) + srcPos.get(i2 * 3 + 1)) / 3f;
            float cz = (srcPos.get(i0 * 3 + 2) + srcPos.get(i1 * 3 + 2) + srcPos.get(i2 * 3 + 2)) / 3f;

            if (predicate.include(cx, cy, cz)) {
                newIndices.add(mapVert(i0, oldToNew, newToOld));
                newIndices.add(mapVert(i1, oldToNew, newToOld));
                newIndices.add(mapVert(i2, oldToNew, newToOld));
            }
        }

        if (newIndices.isEmpty()) {
            return null;
        }

        int baseVertCount = newToOld.size();
        List<Vector3f> origPositions = new ArrayList<>(baseVertCount);
        List<Vector3f> origNormals = new ArrayList<>(baseVertCount);
        List<Vector3f> positions = new ArrayList<>(baseVertCount);
        List<int[]> boneIndices = new ArrayList<>(baseVertCount);
        List<float[]> boneWeights = new ArrayList<>(baseVertCount);

        for (int ni = 0; ni < baseVertCount; ni++) {
            int oi = newToOld.get(ni);
            Vector3f p = new Vector3f(srcPos.get(oi * 3), srcPos.get(oi * 3 + 1), srcPos.get(oi * 3 + 2));
            Vector3f n = new Vector3f(srcNorm.get(oi * 3), srcNorm.get(oi * 3 + 1), srcNorm.get(oi * 3 + 2)).normalizeLocal();
            origPositions.add(p);
            origNormals.add(n);

            float localOffset = baseOffset;
            if (isUpper && addStandingCollar) {
                if (p.y < minY + 0.34f && Math.abs(p.x) < 0.24f) {
                    localOffset *= 1.38f;
                } else if (Math.abs(p.x) > 0.22f) {
                    float armT = FastMath.clamp((Math.abs(p.x) - 0.22f) / Math.max(0.1f, sleeveX - 0.22f), 0f, 1f);
                    localOffset *= (1.16f - 0.30f * armT);
                }
            } else if (!isUpper && baseOffset >= 0.008f) {
                float legT = FastMath.clamp((p.y - minY) / Math.max(0.1f, maxY - minY), 0f, 1f);
                localOffset *= (0.72f + 0.56f * FastMath.sin(legT * FastMath.PI));
                if (legT > 0.72f) {
                    localOffset = Math.max(localOffset, baseOffset * 1.15f);
                }
            }
            positions.add(p.add(n.mult(localOffset)));

            int[] bi = new int[boneComponents];
            for (int k = 0; k < boneComponents; k++) {
                bi[k] = readBoneIndex(srcBoneIdxData, boneIdxFmt, oi * boneComponents + k);
            }
            boneIndices.add(bi);

            float[] bw = new float[weightComponents];
            for (int k = 0; k < weightComponents; k++) {
                bw[k] = srcWt.get(oi * weightComponents + k);
            }
            boneWeights.add(bw);
        }

        // 2. Spatially-welded adjacency & open boundary detection
        Map<Long, List<Integer>> spatialGroups = new HashMap<>();
        int[] vertToGroup = new int[baseVertCount];
        List<List<Integer>> groupMembers = new ArrayList<>();

        for (int i = 0; i < baseVertCount; i++) {
            long key = spatialKey(origPositions.get(i));
            List<Integer> grp = spatialGroups.get(key);
            if (grp == null) {
                grp = new ArrayList<>();
                spatialGroups.put(key, grp);
                groupMembers.add(grp);
            }
            grp.add(i);
        }
        for (int g = 0; g < groupMembers.size(); g++) {
            for (int vi : groupMembers.get(g)) {
                vertToGroup[vi] = g;
            }
        }

        int groupCount = groupMembers.size();
        @SuppressWarnings("unchecked")
        Set<Integer>[] groupAdj = new HashSet[groupCount];
        for (int g = 0; g < groupCount; g++) {
            groupAdj[g] = new HashSet<>();
        }

        Map<Long, Integer> edgeCount = new HashMap<>();
        List<int[]> triGroupEdges = new ArrayList<>();
        for (int i = 0; i < newIndices.size(); i += 3) {
            int a = newIndices.get(i);
            int b = newIndices.get(i + 1);
            int c = newIndices.get(i + 2);
            int ga = vertToGroup[a], gb = vertToGroup[b], gc = vertToGroup[c];
            groupAdj[ga].add(gb); groupAdj[ga].add(gc);
            groupAdj[gb].add(ga); groupAdj[gb].add(gc);
            groupAdj[gc].add(ga); groupAdj[gc].add(gb);

            incrementUndirectedEdge(edgeCount, ga, gb);
            incrementUndirectedEdge(edgeCount, gb, gc);
            incrementUndirectedEdge(edgeCount, gc, ga);
            triGroupEdges.add(new int[]{a, b, ga, gb});
            triGroupEdges.add(new int[]{b, c, gb, gc});
            triGroupEdges.add(new int[]{c, a, gc, ga});
        }

        boolean[] isBoundaryGroup = new boolean[groupCount];
        List<int[]> boundaryEdges = new ArrayList<>();
        for (int[] e : triGroupEdges) {
            if (edgeCount.getOrDefault(undirectedKey(e[2], e[3]), 0) == 1) {
                isBoundaryGroup[e[2]] = true;
                isBoundaryGroup[e[3]] = true;
                boundaryEdges.add(e);
            }
        }

        // 2B. Snap boundary vertices smoothly onto crisp tailored hems, cuffs, and necklines (eliminates zigzag edges!)
        float neckSnapWidth = addStandingCollar ? 0.075f : 0.088f;
        for (int g = 0; g < groupCount; g++) {
            if (!isBoundaryGroup[g]) {
                continue;
            }
            int rep = groupMembers.get(g).get(0);
            Vector3f p = positions.get(rep).clone();
            if (isUpper) {
                if (p.y < minY + 0.055f) {
                    p.y = minY; // Razor-straight horizontal waist hem!
                } else if (Math.abs(p.x) > sleeveX - 0.055f && sleeveX > 0.25f) {
                    p.x = Math.signum(p.x) * sleeveX; // Crisp sleeve cuff!
                } else if (p.y > maxY - 0.085f && Math.abs(p.x) < neckSnapWidth) {
                    p.y = upperNeckLimitY(p.x, p.z, maxY, isFemale, addStandingCollar); // Smooth curved neckline!
                }
            } else {
                if (p.y < minY + 0.055f) {
                    p.y = minY; // Crisp ankle/short cuff!
                } else if (p.y > maxY - 0.055f) {
                    p.y = maxY; // Crisp horizontal waistband!
                }
            }
            for (int vi : groupMembers.get(g)) {
                positions.get(vi).set(p);
            }
        }

        // 3. Spatially-welded Laplacian drape smoothing (smooths out bare abs/ribcage while enforcing clearance)
        float minClearance = Math.max(0.0042f, baseOffset * 0.72f);
        for (int pass = 0; pass < smoothPasses; pass++) {
            Vector3f[] groupPos = new Vector3f[groupCount];
            for (int g = 0; g < groupCount; g++) {
                groupPos[g] = positions.get(groupMembers.get(g).get(0)).clone();
            }
            Vector3f[] nextGroupPos = new Vector3f[groupCount];
            for (int g = 0; g < groupCount; g++) {
                if (isBoundaryGroup[g] || groupAdj[g].isEmpty()) {
                    nextGroupPos[g] = groupPos[g];
                    continue;
                }
                Vector3f avg = new Vector3f();
                for (int nb : groupAdj[g]) {
                    avg.addLocal(groupPos[nb]);
                }
                avg.multLocal(1f / groupAdj[g].size());
                Vector3f smoothed = new Vector3f().interpolateLocal(groupPos[g], avg, 0.42f);

                int rep = groupMembers.get(g).get(0);
                Vector3f origP = origPositions.get(rep);
                Vector3f origN = origNormals.get(rep);
                float clearance = smoothed.subtract(origP).dot(origN);
                if (clearance < minClearance) {
                    smoothed.addLocal(origN.mult(minClearance - clearance));
                }
                nextGroupPos[g] = smoothed;
            }
            for (int g = 0; g < groupCount; g++) {
                for (int vi : groupMembers.get(g)) {
                    positions.get(vi).set(nextGroupPos[g]);
                }
            }
        }

        // 4. Extrude smooth 3D standing collar on tracksuit jacket + clean inward thickness rims
        if (addStandingCollar) {
            Map<Integer, Integer> neckRingOuter = new HashMap<>();
            Map<Integer, Integer> neckRingInner = new HashMap<>();
            Map<Integer, Integer> hemMap = new HashMap<>();
            for (int[] e : boundaryEdges) {
                int va = e[0], vb = e[1];
                Vector3f pa = positions.get(va);
                Vector3f pb = positions.get(vb);
                boolean isNeckEdge = pa.y > (maxY - 0.08f) && pb.y > (maxY - 0.08f)
                        && Math.abs(pa.x) < 0.115f && Math.abs(pb.x) < 0.115f;
                if (isNeckEdge) {
                    int oa = getOrExtrudeCollar(va, neckRingOuter, positions, origNormals, boneIndices, boneWeights,
                            0.040f, 0.004f);
                    int ob = getOrExtrudeCollar(vb, neckRingOuter, positions, origNormals, boneIndices, boneWeights,
                            0.040f, 0.004f);
                    newIndices.add(va); newIndices.add(vb); newIndices.add(ob);
                    newIndices.add(va); newIndices.add(ob); newIndices.add(oa);

                    int ia = getOrExtrudeCollar(va, neckRingInner, positions, origNormals, boneIndices, boneWeights,
                            0.034f, -0.008f);
                    int ib = getOrExtrudeCollar(vb, neckRingInner, positions, origNormals, boneIndices, boneWeights,
                            0.034f, -0.008f);
                    newIndices.add(oa); newIndices.add(ob); newIndices.add(ib);
                    newIndices.add(oa); newIndices.add(ib); newIndices.add(ia);
                } else {
                    int ta = getOrExtrudeHem(va, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0075f);
                    int tb = getOrExtrudeHem(vb, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0075f);
                    newIndices.add(va); newIndices.add(vb); newIndices.add(tb);
                    newIndices.add(va); newIndices.add(tb); newIndices.add(ta);
                }
            }
        } else {
            Map<Integer, Integer> hemMap = new HashMap<>();
            for (int[] e : boundaryEdges) {
                int va = e[0], vb = e[1];
                int ta = getOrExtrudeHem(va, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0055f);
                int tb = getOrExtrudeHem(vb, hemMap, positions, origNormals, boneIndices, boneWeights, -0.0055f);
                newIndices.add(va); newIndices.add(vb); newIndices.add(tb);
                newIndices.add(va); newIndices.add(tb); newIndices.add(ta);
            }
        }

        // 5. Recompute smooth vertex normals across welded garment shell
        Vector3f[] smoothNormals = computeSmoothNormals(positions, newIndices);

        // 6. Seam-free UV mapping (no 0/1 cylindrical wrap glitches!):
        //    Duplicate triangles cleanly per-region (front panel vs back panel vs sleeve) only when straddling z=0,
        //    mapping front center to u=0.25 (zipper) and back center to u=0.75 (clean solid back) and sleeves to outer stripe!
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
            int region; // 0 = front torso/legs, 1 = back torso/legs, 2 = sleeve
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

        // 7. Pack final GPU-skinned jME Mesh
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
        garment.setMaxNumWeights(Math.max(1, source.getMaxNumWeights()));

        garment.updateBound();
        garment.updateCounts();
        return garment;
    }

    /**
     * Seam-free garment UV layout:
     * - Upper front panel (region 0): u in [0.04..0.46], front zipper center at u = 0.25
     * - Upper back panel (region 1):  u in [0.54..0.96], clean solid back center at u = 0.75 (NO zipper!)
     * - Upper sleeves (region 2):     u in [0.76..0.98], top ridge of arm maps to u = 0.87 (clean narrow outer stripe!)
     * - Lower front/back panels:      front u in [0.04..0.46], back u in [0.54..0.96], outer thigh/calf edge at u ~ 0.06 / 0.44 / 0.56 / 0.94
     */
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
            // Dedicated sleeve UV strip in u in [0.85..0.98] (completely separate from back torso [0.52..0.82])
            float armY = FastMath.clamp((p.y - 1.37f) / 0.14f, -1f, 1f);
            float armZ = FastMath.clamp(p.z / 0.09f, -1f, 1f);
            u = (armY >= 0.25f) ? (0.915f + armZ * 0.055f) : (0.67f + armZ * 0.04f);
            v = FastMath.clamp((Math.abs(p.x) - 0.20f) / 0.48f, 0.08f, 0.85f);
        } else if (isUpper) {
            float nx = FastMath.clamp(p.x / 0.24f, -1f, 1f);
            // Front torso u in [0.05..0.45] (zipper at 0.25), Back torso u in [0.52..0.82] (center at 0.67, zero overlap with sleeves!)
            u = (region == 0) ? (0.25f + nx * 0.20f) : (0.67f - nx * 0.15f);
            v = FastMath.clamp((p.y - uvMinY) / uvSpanY, 0f, 1f);
        } else {
            // Lower garment: map outer side of each leg toward panel outer edges (u near 0.06 / 0.44 / 0.56 / 0.94)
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

    private static int mapVert(int oldIdx, Map<Integer, Integer> oldToNew, List<Integer> newToOld) {
        Integer mapped = oldToNew.get(oldIdx);
        if (mapped != null) {
            return mapped;
        }
        int next = newToOld.size();
        oldToNew.put(oldIdx, next);
        newToOld.add(oldIdx);
        return next;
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
