package com.irontitan.jme.character;

import com.irontitan.jme.GymTextureGenerator;
import com.irontitan.jme.character.GarmentTextureGenerator.PbrTextureSet;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.mesh.IndexBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import com.jme3.util.MipMapGenerator;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Phase 7 Realistic Hair Geometry & Procedural Combed Hair-Strand PBR Builder.
 * Replaces coarse triangle-blob scalp caps with:
 * - Exact Sutherland-Hodgman analytical hairline clipping (smooth arched feminine forehead hairline,
 *   natural temple taper behind ears, zero jagged bangs, zero ear blobs)
 * - Smooth feathered crown scalp volume with swept-back radial strand UVs aligned into the hair tie
 * - Sculpted side-swept crown locks & subtle framing wisps for natural silhouette richness
 * - Ribbed fabric hair tie / scrunchie
 * - Full, silky, multi-layered cascading 3D ponytail locks with realistic gravity curve and taper
 * - High-resolution 512x512 fine combed hair strand BaseColor + OpenGL Normal + AO/Roughness PBR textures.
 */
public final class HairMeshBuilder {

    private static final int STRAND_TEX_SIZE = 512;
    private static PbrTextureSet sharedNeutralHairSet;

    private static final class ScalpClipVert {
        final Vector3f pos;
        final Vector3f norm;

        ScalpClipVert(Vector3f pos, Vector3f norm) {
            this.pos = pos;
            this.norm = norm;
        }
    }

    private HairMeshBuilder() {
    }

    /**
     * Returns a shared neutral-white combed anisotropic hair strand PBR texture set
     * (reused across all hair & eyebrow colors via BaseColor tint -> saves ~36 MB VRAM!).
     */
    public static PbrTextureSet getSharedNeutralHairStrandTextures() {
        if (sharedNeutralHairSet == null) {
            sharedNeutralHairSet = createCombedHairStrandTextures(new ColorRGBA(0.86f, 0.85f, 0.84f, 1f));
        }
        return sharedNeutralHairSet;
    }

    /**
     * Generates a dedicated fine combed anisotropic-like hair strand PBR texture set
     * aligned with V = root (0) -> tip (1) and U = lateral strand index.
     */
    public static PbrTextureSet createCombedHairStrandTextures(ColorRGBA hairColor) {
        int size = STRAND_TEX_SIZE;
        ByteBuffer baseBuf = BufferUtils.createByteBuffer(size * size * 4);
        ByteBuffer normBuf = BufferUtils.createByteBuffer(size * size * 4);
        ByteBuffer mrBuf = BufferUtils.createByteBuffer(size * size * 4);

        // Precompute fine individual strand properties across U (180+ distinct hair fibers per wrap!)
        Random rng = new Random(Math.round(hairColor.r * 997 + hairColor.g * 571 + hairColor.b * 313));
        float[] strandTone = new float[size];
        float[] strandRough = new float[size];
        float[] strandWavePhase = new float[size];
        float[] strandHeight = new float[size];

        for (int x = 0; x < size; x++) {
            float u = x / (float) size;
            // Multi-scale lock clumping + fine individual hair strand variation
            float clump = FastMath.sin(u * FastMath.TWO_PI * 16f) * 0.35f
                    + FastMath.sin(u * FastMath.TWO_PI * 42f + 1.1f) * 0.25f;
            float fiber = FastMath.sin(u * FastMath.TWO_PI * 140f + rng.nextFloat() * 0.9f) * 0.40f;
            strandTone[x] = clump * 0.14f + fiber * 0.12f + (rng.nextFloat() - 0.5f) * 0.08f;
            strandRough[x] = 0.50f - clump * 0.06f + (rng.nextFloat() - 0.5f) * 0.09f;
            strandWavePhase[x] = (x * 0.065f) + clump * 0.8f;
            strandHeight[x] = 0.5f + clump * 0.28f + fiber * 0.22f;
        }

        // Boost dark hair slightly in linear/sRGB while preserving rich natural chestnut/blonde/black/auburn tones
        float baseR = FastMath.clamp(hairColor.r * 1.15f + 0.025f, 0.04f, 0.96f);
        float baseG = FastMath.clamp(hairColor.g * 1.15f + 0.020f, 0.03f, 0.94f);
        float baseB = FastMath.clamp(hairColor.b * 1.15f + 0.015f, 0.025f, 0.90f);

        for (int y = 0; y < size; y++) {
            float v = y / (float) (size - 1);
            // Natural darker scalp root depth (v near 0) -> subtly sun-warmed mid-lengths & tips
            float rootDepth = 0.72f + 0.28f * FastMath.clamp(v / 0.22f, 0f, 1f);
            float tipWarmth = 1.0f + 0.10f * FastMath.clamp((v - 0.45f) / 0.55f, 0f, 1f);
            // Subtle silky specular highlight sheen band across hair curvature
            float silkBand = (float) Math.exp(-Math.pow((v - 0.42f) / 0.22f, 2.0)) * 0.09f;

            for (int x = 0; x < size; x++) {
                // Slight organic hair wave shift along V so fibers gently undulate
                int sx = Math.floorMod(x + Math.round(FastMath.sin(v * FastMath.TWO_PI * 2.5f + strandWavePhase[x]) * 2.2f), size);
                int sxL = (sx - 1 + size) % size;
                int sxR = (sx + 1) % size;

                float tone = 1.0f + strandTone[sx];
                float shade = rootDepth * tipWarmth * tone + silkBand;

                float r = FastMath.clamp(baseR * shade + silkBand * 0.28f, 0f, 1f);
                float g = FastMath.clamp(baseG * shade + silkBand * 0.24f, 0f, 1f);
                float b = FastMath.clamp(baseB * shade + silkBand * 0.18f, 0f, 1f);

                // Crisp lateral combed strand normal ridges + subtle longitudinal wave
                float dHdx = (strandHeight[sxL] - strandHeight[sxR]) * 1.45f;
                float dHdy = FastMath.cos(v * FastMath.TWO_PI * 2.5f + strandWavePhase[sx]) * 0.09f;
                float invLen = 1f / FastMath.sqrt(dHdx * dHdx + dHdy * dHdy + 1.0f);
                float nx = dHdx * invLen;
                float ny = dHdy * invLen;
                float nz = invLen;

                // Packed AO(R) + Roughness(G) + Metallic(B=0.02)
                float ao = FastMath.clamp((0.68f + 0.32f * FastMath.clamp(v / 0.18f, 0f, 1f))
                        * (0.82f + 0.24f * strandHeight[sx]), 0.45f, 1.0f);
                float rough = FastMath.clamp(strandRough[sx] - silkBand * 0.45f, 0.36f, 0.72f);

                putByte4(baseBuf, clampByte(r * 255f), clampByte(g * 255f), clampByte(b * 255f), 255);
                putByte4(normBuf, clampByte((nx * 0.5f + 0.5f) * 255f), clampByte((ny * 0.5f + 0.5f) * 255f),
                        clampByte((nz * 0.5f + 0.5f) * 255f), 255);
                putByte4(mrBuf, clampByte(ao * 255f), clampByte(rough * 255f), 6, 255);
            }
        }

        baseBuf.flip();
        normBuf.flip();
        mrBuf.flip();
        return new PbrTextureSet(
                makeHairTex(baseBuf, size, ColorSpace.sRGB),
                makeHairTex(normBuf, size, ColorSpace.Linear),
                makeHairTex(mrBuf, size, ColorSpace.Linear)
        );
    }

    public static Node buildAthleticPonytail(Mesh femaleBodyMesh, Material hairMat, Material hairTieMat) {
        Node root = new Node("Hair_AthleticPonytail");
        Vector3f tieAnchor = new Vector3f(0f, 1.704f, -0.104f);

        // 1. Exact analytical hairline-clipped smooth contoured scalp hair cap (ZERO jagged bangs, ZERO ear blobs!)
        Mesh scalpMesh = buildSmoothClippedScalpCap(femaleBodyMesh, tieAnchor);
        if (scalpMesh != null) {
            Geometry scalpGeo = new Geometry("PonytailScalpCap", scalpMesh);
            scalpGeo.setMaterial(hairMat);
            scalpGeo.setShadowMode(ShadowMode.Cast);
            root.attachChild(scalpGeo);
        }

        // 2. Sculpted swept-back layered crown locks & soft feminine side-framing temple wisps
        Mesh crownLocks = buildSweptCrownLocks(tieAnchor);
        Geometry crownGeo = new Geometry("PonytailCrownLocks", crownLocks);
        crownGeo.setMaterial(hairMat);
        crownGeo.setShadowMode(ShadowMode.Cast);
        root.attachChild(crownGeo);

        // 3. Ribbed fabric athletic hair tie / scrunchie neatly cinching ponytail base
        Mesh tieMesh = buildHairTieRing(tieAnchor, 0.029f, 0.0105f);
        Geometry tieGeo = new Geometry("PonytailTie", tieMesh);
        tieGeo.setMaterial(hairTieMat);
        tieGeo.setShadowMode(ShadowMode.Cast);
        root.attachChild(tieGeo);

        // 4. Full, silky, multi-layered cascading ponytail locks with natural gravity curve & flow
        Mesh tailMesh = buildCascadingPonytailStrands(tieAnchor);
        Geometry tailGeo = new Geometry("PonytailStrands", tailMesh);
        tailGeo.setMaterial(hairMat);
        tailGeo.setShadowMode(ShadowMode.Cast);
        root.attachChild(tailGeo);

        return root;
    }

    /**
     * Clips the female head mesh cleanly along a smooth analytical hairline curve y >= hairlineHeight(x, z),
     * avoiding ears completely, feathering smoothly from hairline up to lush combed crown volume,
     * and generating combed radial UVs flowing cleanly into the ponytail tie!
     */
    private static Mesh buildSmoothClippedScalpCap(Mesh bodyMesh, Vector3f tieAnchor) {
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
        int vCount = bodyMesh.getVertexCount();
        ScalpClipVert[] src = new ScalpClipVert[vCount];
        for (int i = 0; i < vCount; i++) {
            src[i] = new ScalpClipVert(
                    new Vector3f(srcPos.get(i * 3), srcPos.get(i * 3 + 1), srcPos.get(i * 3 + 2)),
                    new Vector3f(srcNorm.get(i * 3), srcNorm.get(i * 3 + 1), srcNorm.get(i * 3 + 2)).normalizeLocal()
            );
        }

        List<Vector3f> origVerts = new ArrayList<>(1200);
        List<Vector3f> origNorms = new ArrayList<>(1200);
        List<Integer> indices = new ArrayList<>(3600);
        Map<Long, Integer> welded = new HashMap<>(1200);
        List<ScalpClipVert> poly = new ArrayList<>(6);
        List<ScalpClipVert> outPoly = new ArrayList<>(6);

        int triCount = idxBuf.size() / 3;
        for (int t = 0; t < triCount; t++) {
            int i0 = idxBuf.get(t * 3);
            int i1 = idxBuf.get(t * 3 + 1);
            int i2 = idxBuf.get(t * 3 + 2);
            // Quick vertical reject (head starts above y = 1.54)
            if (src[i0].pos.y < 1.54f && src[i1].pos.y < 1.54f && src[i2].pos.y < 1.54f) {
                continue;
            }

            poly.clear();
            poly.add(src[i0]);
            poly.add(src[i1]);
            poly.add(src[i2]);

            // Clip cleanly against smooth arched hairline curve: signedDist = y - hairlineHeight(x, z) >= 0
            outPoly.clear();
            for (int e = 0; e < poly.size(); e++) {
                ScalpClipVert a = poly.get(e);
                ScalpClipVert b = poly.get((e + 1) % poly.size());
                float da = a.pos.y - hairlineHeight(a.pos.x, a.pos.z);
                float db = b.pos.y - hairlineHeight(b.pos.x, b.pos.z);
                boolean aIn = (da >= -1e-5f);
                boolean bIn = (db >= -1e-5f);
                if (aIn && bIn) {
                    outPoly.add(b);
                } else if (aIn) {
                    float f = FastMath.clamp(da / (da - db), 0.001f, 0.999f);
                    outPoly.add(interpScalp(a, b, f));
                } else if (bIn) {
                    float f = FastMath.clamp(da / (da - db), 0.001f, 0.999f);
                    outPoly.add(interpScalp(a, b, f));
                    outPoly.add(b);
                }
            }

            if (outPoly.size() < 3) {
                continue;
            }
            // Skip stray ear-tip protrusion triangles (absX > 0.082 near z in [-0.04, 0.03] and y < 1.665)
            float avgX = 0f, avgY = 0f, avgZ = 0f;
            for (ScalpClipVert v : outPoly) {
                avgX += Math.abs(v.pos.x);
                avgY += v.pos.y;
                avgZ += v.pos.z;
            }
            avgX /= outPoly.size();
            avgY /= outPoly.size();
            avgZ /= outPoly.size();
            if (avgX > 0.077f && avgY < 1.668f && avgZ > -0.045f && avgZ < 0.025f) {
                continue;
            }

            int v0 = registerScalpVert(outPoly.get(0), welded, origVerts, origNorms);
            for (int k = 1; k < outPoly.size() - 1; k++) {
                int v1 = registerScalpVert(outPoly.get(k), welded, origVerts, origNorms);
                int v2 = registerScalpVert(outPoly.get(k + 1), welded, origVerts, origNorms);
                if (v0 != v1 && v1 != v2 && v2 != v0) {
                    indices.add(v0);
                    indices.add(v1);
                    indices.add(v2);
                }
            }
        }

        if (indices.isEmpty()) {
            return null;
        }

        // Sculpt smooth feathered crown volume + combed radial UVs pointing back into ponytail tie
        int n = origVerts.size();
        List<Vector3f> verts = new ArrayList<>(n);
        List<Float> uvs = new ArrayList<>(n * 2);

        for (int i = 0; i < n; i++) {
            Vector3f orig = origVerts.get(i);
            Vector3f norm = origNorms.get(i);

            float distAboveHairline = Math.max(0f, orig.y - hairlineHeight(orig.x, orig.z));
            // Smooth feathered ramp: hugs scalp at +1.5mm at hairline, rising smoothly to +13mm full crown volume
            float feather = FastMath.clamp(distAboveHairline / 0.042f, 0f, 1f);
            feather = feather * feather * (3f - 2f * feather);

            float crownFactor = FastMath.clamp((orig.y - 1.63f) / 0.13f, 0f, 1f);
            float volume = 0.0018f + (0.0072f + 0.0055f * crownFactor) * feather;

            // Gentle pull-back lift toward the ponytail tie on upper back crown
            float distToTie = orig.distance(tieAnchor);
            float tieGather = FastMath.clamp(1.0f - distToTie / 0.11f, 0f, 1f);
            Vector3f out = orig.add(norm.mult(volume));
            out.y += 0.0045f * crownFactor * feather;
            if (tieGather > 0.02f) {
                out.interpolateLocal(tieAnchor, tieGather * 0.14f);
            }
            verts.add(out);

            // Combed radial UV layout:
            // u = azimuth around ponytail tie axis (fine strands wrap smoothly around scalp!)
            // v = 0 at hairline -> 1 at ponytail tie (strands literally stream straight back into the tie!)
            float dx = orig.x;
            float dy = orig.y - 1.655f;
            float uAngle = (FastMath.atan2(dx, dy) / FastMath.TWO_PI) + 0.5f;
            float vFlow = FastMath.clamp(1.0f - (distToTie / 0.24f), 0.02f, 0.98f);
            uvs.add(uAngle * 3.0f);
            uvs.add(vFlow * 1.4f);
        }

        // 2 gentle Laplacian passes over interior scalp vertices to eliminate any base-mesh facet creases
        Map<Long, List<Integer>> adj = buildAdjacency(n, indices);
        for (int pass = 0; pass < 2; pass++) {
            List<Vector3f> smoothed = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                float distAbove = origVerts.get(i).y - hairlineHeight(origVerts.get(i).x, origVerts.get(i).z);
                List<Integer> nbs = adj.get((long) i);
                if (distAbove < 0.008f || nbs == null || nbs.isEmpty()) {
                    smoothed.add(verts.get(i).clone());
                    continue;
                }
                Vector3f avg = new Vector3f();
                for (int nb : nbs) {
                    avg.addLocal(verts.get(nb));
                }
                avg.multLocal(1f / nbs.size());
                Vector3f p = new Vector3f().interpolateLocal(verts.get(i), avg, 0.35f);
                // Enforce positive outward clearance above bare skull
                Vector3f o = origVerts.get(i);
                Vector3f nm = origNorms.get(i);
                float clr = p.subtract(o).dot(nm);
                if (clr < 0.0030f) {
                    p.addLocal(nm.mult(0.0030f - clr));
                }
                smoothed.add(p);
            }
            verts = smoothed;
        }

        return finalizeMesh(verts, uvs, indices, true);
    }

    /**
     * Smooth C1 natural arched feminine hairline safely above eyebrows (eyebrows maxY = 1.687)
     * and gracefully curving behind the ears toward the nape of the neck.
     */
    private static float hairlineHeight(float x, float z) {
        float absX = Math.abs(x);
        // Front forehead arch (z > 0.025): soft rounded oval forehead framing
        if (z > 0.025f) {
            float t = FastMath.clamp(absX / 0.072f, 0f, 1f);
            float arch = t * t * (3f - 2f * t);
            return 1.714f - 0.036f * arch;
        }
        // Temple & over-ear curve (z in [-0.035, 0.025]): tucks neatly ABOVE the ear (ear sits around y=1.61..1.655)
        if (z > -0.035f) {
            float t = (0.025f - z) / 0.060f;
            float s = t * t * (3f - 2f * t);
            float earArch = FastMath.sin(s * FastMath.PI) * 0.014f;
            return FastMath.interpolateLinear(s, 1.678f, 1.622f) + earArch;
        }
        // Smooth back-of-head nape curve
        float t = FastMath.clamp(absX / 0.068f, 0f, 1f);
        return 1.576f + 0.044f * (t * t);
    }

    /**
     * Adds sleek, flush-hugging crown hair sweeps & delicate temple framing strands
     * so the top/forehead silhouette has natural layered hair depth with zero protruding side loops.
     */
    private static Mesh buildSweptCrownLocks(Vector3f tieAnchor) {
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        // 3 close-hugging central swept-back crown ribbons arcing smoothly from forehead directly into the hair tie
        float[][] crownPaths = {
                // sideX, frontStartY, crownPeakY, midX, ribbonHalfW, ribbonThick
                {-0.018f, 1.714f, 1.758f, -0.022f, 0.022f, 0.0055f},
                { 0.018f, 1.714f, 1.758f,  0.022f, 0.022f, 0.0055f},
                { 0.000f, 1.718f, 1.762f,  0.000f, 0.020f, 0.0055f}
        };

        for (float[] p : crownPaths) {
            Vector3f[] curve = {
                    new Vector3f(p[0], p[1], 0.064f - Math.abs(p[0]) * 0.35f),
                    new Vector3f(p[3] * 0.90f, p[2] - 0.009f, 0.026f),
                    new Vector3f(p[3], p[2], -0.022f),
                    new Vector3f(p[3] * 0.55f, p[2] - 0.024f, -0.068f),
                    tieAnchor.add(p[0] * 0.12f, 0.005f, 0.006f)
            };
            float[] widths = {p[4] * 0.55f, p[4], p[4] * 1.02f, p[4] * 0.78f, p[4] * 0.40f};
            float[] thicks = {0.0025f, p[5], p[5], p[5] * 0.85f, 0.004f};
            addSculptedHairRibbon(verts, uvs, indices, curve, widths, thicks, 10, 0.12f);
        }

        // 2 delicate soft side-swept temple framing wisps hugging closely along cheekbones
        for (float side : new float[]{-1f, 1f}) {
            Vector3f[] wisp = {
                    new Vector3f(side * 0.052f, 1.694f, 0.048f),
                    new Vector3f(side * 0.063f, 1.672f, 0.041f),
                    new Vector3f(side * 0.066f, 1.644f, 0.030f),
                    new Vector3f(side * 0.064f, 1.614f, 0.017f),
                    new Vector3f(side * 0.058f, 1.590f, 0.008f)
            };
            float[] wW = {0.0075f, 0.0080f, 0.0068f, 0.0048f, 0.0015f};
            float[] wT = {0.0028f, 0.0032f, 0.0028f, 0.0022f, 0.0010f};
            addSculptedHairRibbon(verts, uvs, indices, wisp, wW, wT, 8, 0.55f);
        }

        return finalizeMesh(verts, uvs, indices, false);
    }

    private static Mesh buildHairTieRing(Vector3f center, float majorR, float minorR) {
        int uSegs = 20;
        int vSegs = 12;
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        Vector3f axis = new Vector3f(0f, 0.44f, -0.898f).normalizeLocal();
        Vector3f right = Vector3f.UNIT_X;
        Vector3f up = axis.cross(right).normalizeLocal();

        for (int i = 0; i <= uSegs; i++) {
            float u = (i / (float) uSegs) * FastMath.TWO_PI;
            float scrunch = 1.0f + 0.08f * FastMath.sin(u * 10f);
            Vector3f radial = right.mult(FastMath.cos(u)).addLocal(up.mult(FastMath.sin(u)));
            Vector3f ringCenter = center.add(radial.mult(majorR));
            for (int j = 0; j <= vSegs; j++) {
                float v = (j / (float) vSegs) * FastMath.TWO_PI;
                Vector3f p = ringCenter.add(radial.mult(FastMath.cos(v) * minorR * scrunch))
                        .addLocal(axis.mult(FastMath.sin(v) * minorR * scrunch));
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

    /**
     * Builds a lush, naturally arched, multi-layered cascading ponytail with 9 overlapping
     * softly waved locks (rich top crown arc, voluminous mid-sweep, silky tapered tips).
     */
    private static Mesh buildCascadingPonytailStrands(Vector3f anchor) {
        List<Vector3f> verts = new ArrayList<>();
        List<Float> uvs = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        // Smooth 9-station arched cascade curve flowing gracefully down between shoulder blades
        Vector3f[] corePath = {
                anchor.clone(),
                anchor.add(0f, 0.024f, -0.036f),
                anchor.add(0f, 0.012f, -0.074f),
                anchor.add(0f, -0.032f, -0.102f),
                anchor.add(0f, -0.098f, -0.116f),
                anchor.add(0f, -0.172f, -0.116f),
                anchor.add(0f, -0.244f, -0.108f),
                anchor.add(0f, -0.308f, -0.096f),
                anchor.add(0f, -0.356f, -0.088f)
        };
        float[] coreW = {0.024f, 0.044f, 0.056f, 0.060f, 0.056f, 0.048f, 0.036f, 0.022f, 0.005f};
        float[] coreT = {0.020f, 0.032f, 0.038f, 0.038f, 0.034f, 0.028f, 0.020f, 0.012f, 0.004f};
        addSculptedHairRibbon(verts, uvs, indices, corePath, coreW, coreT, 14, 0.15f);

        // 8 layered outer & side cascading hair locks with subtle S-wave movement & natural tip stagger
        float[][] locks = {
                // dxSpread, dySpread, dzSpread, waveAmp, wavePhase, widthScale, lengthScale
                {-0.032f,  0.016f, -0.012f, -0.016f, 0.2f, 0.56f, 0.96f},
                { 0.032f,  0.016f, -0.012f,  0.016f, 0.8f, 0.56f, 0.98f},
                {-0.044f, -0.004f,  0.002f, -0.020f, 1.5f, 0.46f, 0.88f},
                { 0.044f, -0.004f,  0.002f,  0.020f, 2.1f, 0.46f, 0.90f},
                { 0.000f,  0.024f, -0.020f,  0.008f, 0.5f, 0.58f, 1.02f},
                {-0.022f, -0.012f,  0.014f, -0.012f, 2.6f, 0.44f, 0.94f},
                { 0.022f, -0.012f,  0.014f,  0.012f, 3.1f, 0.44f, 0.92f},
                { 0.000f, -0.016f,  0.016f, -0.007f, 1.2f, 0.48f, 0.86f}
        };

        for (float[] lk : locks) {
            Vector3f[] lp = new Vector3f[corePath.length];
            float[] lw = new float[corePath.length];
            float[] lt = new float[corePath.length];
            for (int k = 0; k < corePath.length; k++) {
                float t = k / (float) (corePath.length - 1);
                float env = FastMath.sin(t * FastMath.PI);
                float wave = FastMath.sin(t * FastMath.PI * 1.75f + lk[4]) * lk[3] * (0.35f + 0.65f * t);
                Vector3f delta = corePath[k].subtract(anchor).multLocal(lk[6]);
                lp[k] = anchor.add(delta).addLocal(
                        lk[0] * env + wave,
                        lk[1] * env,
                        lk[2] * env
                );
                lw[k] = coreW[k] * lk[5];
                lt[k] = coreT[k] * lk[5] * 0.78f;
            }
            addSculptedHairRibbon(verts, uvs, indices, lp, lw, lt, 10, 0.25f);
        }

        return finalizeMesh(verts, uvs, indices, false);
    }

    /**
     * Generates a smooth, organically contoured sculpted hair lock ribbon along an arbitrary 3D path,
     * with verified outward-facing normals and clean strand-aligned UVs (v: root 0 -> tip 1).
     */
    private static void addSculptedHairRibbon(List<Vector3f> verts, List<Float> uvs, List<Integer> indices,
                                              Vector3f[] path, float[] halfWidths, float[] halfThicks,
                                              int ringPts, float uvOffset) {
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

            Vector3f ref = Math.abs(tangent.x) < 0.88f ? Vector3f.UNIT_X : Vector3f.UNIT_Z;
            tangent.cross(ref, up).normalizeLocal();
            up.cross(tangent, right).normalizeLocal();

            float rw = halfWidths[s];
            float rt = halfThicks[s];
            float vCoord = s / (float) (stations - 1);
            for (int j = 0; j <= ringPts; j++) {
                float uCoord = j / (float) ringPts;
                float a = uCoord * FastMath.TWO_PI;
                // Gentle multi-strand fluting without harsh faceted creases
                float flute = 1.0f + 0.055f * FastMath.sin(a * 4f + s * 0.35f);
                Vector3f offset = right.mult(FastMath.cos(a) * rw * flute)
                        .addLocal(up.mult(FastMath.sin(a) * rt * flute));
                verts.add(path[s].add(offset));
                uvs.add(uCoord * 1.4f + uvOffset);
                uvs.add(vCoord);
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

    private static ScalpClipVert interpScalp(ScalpClipVert a, ScalpClipVert b, float t) {
        return new ScalpClipVert(
                new Vector3f().interpolateLocal(a.pos, b.pos, t),
                new Vector3f().interpolateLocal(a.norm, b.norm, t).normalizeLocal()
        );
    }

    private static int registerScalpVert(ScalpClipVert v, Map<Long, Integer> welded,
                                         List<Vector3f> posList, List<Vector3f> normList) {
        long key = spatialKey(v.pos);
        Integer existing = welded.get(key);
        if (existing != null) {
            return existing;
        }
        int idx = posList.size();
        posList.add(v.pos.clone());
        normList.add(v.norm.clone());
        welded.put(key, idx);
        return idx;
    }

    private static Map<Long, List<Integer>> buildAdjacency(int n, List<Integer> indices) {
        Map<Long, List<Integer>> adj = new HashMap<>(n);
        for (int i = 0; i < indices.size(); i += 3) {
            int a = indices.get(i), b = indices.get(i + 1), c = indices.get(i + 2);
            addNb(adj, a, b); addNb(adj, a, c);
            addNb(adj, b, a); addNb(adj, b, c);
            addNb(adj, c, a); addNb(adj, c, b);
        }
        return adj;
    }

    private static void addNb(Map<Long, List<Integer>> adj, int a, int b) {
        List<Integer> list = adj.computeIfAbsent((long) a, k -> new ArrayList<>(6));
        if (!list.contains(b)) {
            list.add(b);
        }
    }

    private static long spatialKey(Vector3f v) {
        long ix = Math.round(v.x * 2500.0);
        long iy = Math.round(v.y * 2500.0);
        long iz = Math.round(v.z * 2500.0);
        return ((ix & 0x1FFFFFL) << 42) | ((iy & 0x1FFFFFL) << 21) | (iz & 0x1FFFFFL);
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

        // Compute UV-aligned tangent vectors so combed hair strand normals align strictly along hair flow!
        Vector3f[] tanAcc = new Vector3f[n];
        for (int i = 0; i < n; i++) {
            tanAcc[i] = new Vector3f();
        }
        for (int i = 0; i < indices.size(); i += 3) {
            int i0 = indices.get(i), i1 = indices.get(i + 1), i2 = indices.get(i + 2);
            Vector3f p0 = verts.get(i0), p1 = verts.get(i1), p2 = verts.get(i2);
            float u0 = uvs.get(i0 * 2), v0 = uvs.get(i0 * 2 + 1);
            float u1 = uvs.get(i1 * 2), v1 = uvs.get(i1 * 2 + 1);
            float u2 = uvs.get(i2 * 2), v2 = uvs.get(i2 * 2 + 1);
            float du1 = u1 - u0, dv1 = v1 - v0;
            float du2 = u2 - u0, dv2 = v2 - v0;
            float det = du1 * dv2 - du2 * dv1;
            if (Math.abs(det) > 1e-7f) {
                float inv = 1f / det;
                e1.set(p1).subtractLocal(p0);
                e2.set(p2).subtractLocal(p0);
                fn.set(
                        (dv2 * e1.x - dv1 * e2.x) * inv,
                        (dv2 * e1.y - dv1 * e2.y) * inv,
                        (dv2 * e1.z - dv1 * e2.z) * inv
                );
                tanAcc[i0].addLocal(fn);
                tanAcc[i1].addLocal(fn);
                tanAcc[i2].addLocal(fn);
            }
        }

        FloatBuffer posBuf = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer normBuf = BufferUtils.createFloatBuffer(n * 3);
        FloatBuffer uvBuf = BufferUtils.createFloatBuffer(n * 2);
        FloatBuffer tanBuf = BufferUtils.createFloatBuffer(n * 4);
        Vector3f tan = new Vector3f();

        for (int i = 0; i < n; i++) {
            Vector3f p = verts.get(i);
            Vector3f nm = normals[i];
            posBuf.put(p.x).put(p.y).put(p.z);
            normBuf.put(nm.x).put(nm.y).put(nm.z);
            uvBuf.put(uvs.get(i * 2)).put(uvs.get(i * 2 + 1));

            tan.set(tanAcc[i]);
            // Gram-Schmidt orthogonalize tangent against vertex normal
            float dot = tan.dot(nm);
            tan.subtractLocal(nm.x * dot, nm.y * dot, nm.z * dot);
            if (tan.lengthSquared() < 1e-6f) {
                Vector3f ref = (Math.abs(nm.y) < 0.92f) ? Vector3f.UNIT_Y : Vector3f.UNIT_Z;
                ref.cross(nm, tan);
            }
            tan.normalizeLocal();
            tanBuf.put(tan.x).put(tan.y).put(tan.z).put(1f);
        }
        posBuf.flip();
        normBuf.flip();
        uvBuf.flip();
        tanBuf.flip();

        int[] idxArr = new int[indices.size()];
        for (int i = 0; i < idxArr.length; i++) {
            idxArr[i] = indices.get(i);
        }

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

    private static Texture2D makeHairTex(ByteBuffer buf, int size, ColorSpace space) {
        Image jmeImg = new Image(Image.Format.RGBA8, size, size, buf, null, space);
        MipMapGenerator.generateMipMaps(jmeImg);
        Texture2D tex = new Texture2D(jmeImg);
        tex.setWrap(Texture.WrapMode.Repeat);
        tex.setMagFilter(Texture.MagFilter.Bilinear);
        tex.setMinFilter(Texture.MinFilter.Trilinear);
        tex.setAnisotropicFilter(GymTextureGenerator.getDefaultAnisotropy());
        return tex;
    }

    private static void putByte4(ByteBuffer buf, int r, int g, int b, int a) {
        buf.put((byte) r);
        buf.put((byte) g);
        buf.put((byte) b);
        buf.put((byte) a);
    }

    private static int clampByte(float v) {
        return Math.max(0, Math.min(255, Math.round(v)));
    }
}
