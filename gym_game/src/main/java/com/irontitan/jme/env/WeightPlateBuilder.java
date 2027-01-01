package com.irontitan.jme.env;

import com.irontitan.jme.GymZoneBuilder;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Cylinder;
import com.jme3.util.BufferUtils;
import com.jme3.util.TangentBinormalGenerator;

import java.util.HashMap;
import java.util.Map;

/**
 * High-detail procedural 3D builder for realistic commercial Olympic weightlifting equipment:
 * - True circular annular weight plates (32-segment bevelled rim, recessed face, machined steel
 *   bushing, and real hollow 50mm center hole) with embossed weight markings (5/10/15/20/25 KG).
 * - Multi-section Olympic barbells with knurled grip zones, IPF ring marks, stepped flanges,
 *   ribbed 50mm sleeves, non-intersecting plate stacks, and quick-release locking collars.
 * - Detailed ergonomic dumbbells with knurled handles, stepped collars, beveled rubber/urethane
 *   heads, and engraved weight end-caps.
 *
 * Caches generated plate meshes per (radius, thickness) so GPU memory stays tiny across the gym.
 */
public final class WeightPlateBuilder {

    public enum PlateSpec {
        KG_25(25, 0.225f, 0.048f),
        KG_20(20, 0.215f, 0.042f),
        KG_15(15, 0.192f, 0.036f),
        KG_10(10, 0.168f, 0.032f),
        KG_5(5, 0.132f, 0.026f);

        public final int kg;
        public final float radius;
        public final float thickness;

        PlateSpec(int kg, float radius, float thickness) {
            this.kg = kg;
            this.radius = radius;
            this.thickness = thickness;
        }
    }

    private static final float OLYMPIC_BORE_RADIUS = 0.0265f; // Real 53mm center hole
    private static final int RADIAL_SEGMENTS = 32;
    private static final Map<String, Mesh> PLATE_BODY_CACHE = new HashMap<>();
    private static final Map<String, Mesh> PLATE_BUSHING_CACHE = new HashMap<>();

    private WeightPlateBuilder() {
    }

    /**
     * Builds a realistic 3D Olympic weight plate oriented along the X axis (barbell shaft axis).
     */
    public static Node buildOlympicPlateX(String name, PlateSpec spec, GymMaterialLibrary mats) {
        Node plate = new Node(name);
        Material faceMat = mats.getPlateMaterial(spec.kg);

        Mesh bodyMesh = getOrCreatePlateBodyMesh(spec.radius, spec.thickness);
        Geometry bodyGeo = new Geometry(name + "_Body", bodyMesh);
        bodyGeo.setMaterial(faceMat);
        bodyGeo.setShadowMode(ShadowMode.CastAndReceive);
        plate.attachChild(bodyGeo);

        Mesh bushingMesh = getOrCreateCenterBushingMesh(spec.thickness);
        Geometry bushingGeo = new Geometry(name + "_Bushing", bushingMesh);
        bushingGeo.setMaterial(mats.brushedSteel);
        bushingGeo.setShadowMode(ShadowMode.CastAndReceive);
        plate.attachChild(bushingGeo);

        return plate;
    }

    /**
     * Builds a loose Olympic weight plate lying flat on the floor (axis along Y, center hole visible!).
     */
    public static Node buildFlatOlympicPlateY(String name, PlateSpec spec, GymMaterialLibrary mats) {
        Node holder = new Node(name);
        Node plateX = buildOlympicPlateX(name + "_X", spec, mats);
        plateX.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Z));
        plateX.setLocalTranslation(0f, spec.thickness * 0.5f, 0f);
        holder.attachChild(plateX);
        return holder;
    }

    /**
     * Builds a realistic commercial Olympic barbell centered at origin along the X axis,
     * with visible diamond-knurled grip sections, chrome IPF rings, stepped flanges,
     * 50mm rotating sleeves, strictly non-intersecting plates, and quick-release locking collars.
     */
    public static Node buildOlympicBarbell(String name,
                                           float totalLength,
                                           PlateSpec[] platesPerSide,
                                           GymMaterialLibrary mats) {
        Node bar = new Node(name);
        float sleeveLen = 0.36f;
        float shaftLen = Math.max(1.24f, totalLength - sleeveLen * 2f);
        float halfShaft = shaftLen * 0.5f;

        // 1. Main polished chrome barbell shaft (28mm diameter)
        addCylX(bar, "ShaftCore", 0.0145f, shaftLen, 0f, 0f, 0f, mats.polishedChrome, 16);

        // 2. Visible diamond-knurled grip sections (center knurl + left & right grip bands)
        addCylX(bar, "CenterKnurl", 0.0154f, 0.14f, 0f, 0f, 0f, mats.knurledSteel, 16);
        float gripOffset = Math.min(0.41f, halfShaft - 0.24f);
        addCylX(bar, "GripKnurlL", 0.0154f, 0.36f, -gripOffset, 0f, 0f, mats.knurledSteel, 16);
        addCylX(bar, "GripKnurlR", 0.0154f, 0.36f, gripOffset, 0f, 0f, mats.knurledSteel, 16);
        // Smooth chrome IPF power ring markers inside the knurl
        addCylX(bar, "RingMarkL", 0.0158f, 0.008f, -0.405f, 0f, 0f, mats.polishedChrome, 16);
        addCylX(bar, "RingMarkR", 0.0158f, 0.008f, 0.405f, 0f, 0f, mats.polishedChrome, 16);

        // 3. Stepped shoulder flanges + ribbed 50mm rotating Olympic sleeves + end caps
        for (float side : new float[]{-1f, 1f}) {
            float flangeX = side * (halfShaft + 0.015f);
            float sleeveCenterX = side * (halfShaft + 0.030f + sleeveLen * 0.5f);
            float endCapX = side * (halfShaft + 0.030f + sleeveLen + 0.006f);
            addCylX(bar, "Flange_" + side, 0.038f, 0.030f, flangeX, 0f, 0f, mats.gunmetalSteel, 20);
            addCylX(bar, "FlangeTrim_" + side, 0.039f, 0.006f, flangeX - side * 0.012f, 0f, 0f, mats.brushedBrassTrim, 20);
            addCylX(bar, "Sleeve_" + side, 0.025f, sleeveLen, sleeveCenterX, 0f, 0f, mats.brushedSteel, 20);
            addCylX(bar, "EndCap_" + side, 0.0255f, 0.012f, endCapX, 0f, 0f, mats.powderCoatedBlack, 16);
        }

        // 4. Mount non-intersecting Olympic weight plates flush against each flange + locking collars!
        if (platesPerSide != null && platesPerSide.length > 0) {
            float cursor = halfShaft + 0.032f; // Outer face of shoulder flange
            for (int i = 0; i < platesPerSide.length; i++) {
                PlateSpec spec = platesPerSide[i];
                float plateX = cursor + spec.thickness * 0.5f;
                Node pL = buildOlympicPlateX("PlateL_" + i + "_" + spec.kg + "kg", spec, mats);
                pL.setLocalTranslation(-plateX, 0f, 0f);
                bar.attachChild(pL);

                Node pR = buildOlympicPlateX("PlateR_" + i + "_" + spec.kg + "kg", spec, mats);
                pR.setLocalTranslation(plateX, 0f, 0f);
                bar.attachChild(pR);

                cursor += spec.thickness + 0.003f; // 3mm realistic gap prevents any z-fighting or intersection
            }

            // Realistic quick-release locking jaw collars flush against outermost plates
            float collarX = cursor + 0.024f;
            for (float side : new float[]{-1f, 1f}) {
                Node collar = buildLockingCollar("LockCollar_" + side, mats);
                collar.setLocalTranslation(side * collarX, 0f, 0f);
                bar.attachChild(collar);
            }
        }

        bar.setShadowMode(ShadowMode.CastAndReceive);
        return bar;
    }

    /**
     * Builds a realistic quick-release Olympic barbell locking jaw collar with latch lever.
     */
    public static Node buildLockingCollar(String name, GymMaterialLibrary mats) {
        Node collar = new Node(name);
        addCylX(collar, "ClampBody", 0.038f, 0.044f, 0f, 0f, 0f, mats.accentCrimson, 16);
        addCylX(collar, "InnerRubber", 0.030f, 0.048f, 0f, 0f, 0f, mats.rubberGrip, 16);
        Geometry latch = new Geometry("ClampLever", new Box(0.014f, 0.028f, 0.010f));
        latch.setLocalTranslation(0f, 0.042f, 0.014f);
        latch.setMaterial(mats.powderCoatedBlack);
        collar.attachChild(latch);
        return collar;
    }

    /**
     * Builds a detailed commercial rubber/urethane dumbbell oriented along the X axis
     * (used in player/NPC hands and pickable gym task items) or rotated along Z on racks.
     */
    public static Node buildDetailedDumbbellX(String name,
                                              int weightKg,
                                              float headRadius,
                                              float headThick,
                                              float handleLen,
                                              GymMaterialLibrary mats) {
        Node db = new Node(name);
        // Contoured ergonomic diamond-knurled chrome handle
        addCylX(db, "HandleCore", 0.0155f, handleLen, 0f, 0f, 0f, mats.knurledSteel, 14);
        addCylX(db, "HandleSwell", 0.0172f, handleLen * 0.42f, 0f, 0f, 0f, mats.knurledSteel, 14);

        // Stepped chrome end collars
        float colX = handleLen * 0.5f;
        addCylX(db, "CollarL", 0.023f, 0.018f, -colX, 0f, 0f, mats.polishedChrome, 14);
        addCylX(db, "CollarR", 0.023f, 0.018f, colX, 0f, 0f, mats.polishedChrome, 14);

        // Anti-roll beveled 8-sided pro rubber heads + engraved weight end-cap medallions
        float headX = colX + headThick * 0.5f;
        addCylX(db, "HeadL", headRadius, headThick, -headX, 0f, 0f, mats.rubberWeight, 8);
        addCylX(db, "HeadR", headRadius, headThick, headX, 0f, 0f, mats.rubberWeight, 8);
        // Outer chamfer trim bands
        addCylX(db, "HeadTrimL", headRadius * 0.90f, headThick + 0.006f, -headX, 0f, 0f, mats.gunmetalSteel, 8);
        addCylX(db, "HeadTrimR", headRadius * 0.90f, headThick + 0.006f, headX, 0f, 0f, mats.gunmetalSteel, 8);

        // Engraved readable weight end-cap discs on both ends
        Material capMat = mats.getDumbbellCapMaterial(weightKg);
        float capOffset = headX + headThick * 0.5f + 0.004f;
        float capRadius = headRadius * 0.64f;
        Geometry capL = new Geometry("CapL", buildEndCapDiscX(capRadius, false));
        capL.setLocalTranslation(-capOffset, 0f, 0f);
        capL.setMaterial(capMat);
        db.attachChild(capL);

        Geometry capR = new Geometry("CapR", buildEndCapDiscX(capRadius, true));
        capR.setLocalTranslation(capOffset, 0f, 0f);
        capR.setMaterial(capMat);
        db.attachChild(capR);

        db.setShadowMode(ShadowMode.CastAndReceive);
        return db;
    }

    // =========================================================================
    // PROCEDURAL ANNULAR HOLLOW-CENTER WEIGHT PLATE MESH GENERATION (CACHED)
    // =========================================================================
    private static Mesh getOrCreatePlateBodyMesh(float radius, float thickness) {
        String key = Math.round(radius * 1000) + "_" + Math.round(thickness * 1000);
        return PLATE_BODY_CACHE.computeIfAbsent(key, k -> createAnnularPlateMesh(radius, thickness));
    }

    private static Mesh getOrCreateCenterBushingMesh(float thickness) {
        String key = String.valueOf(Math.round(thickness * 1000));
        return PLATE_BUSHING_CACHE.computeIfAbsent(key, k -> createHollowBushingMesh(thickness + 0.004f));
    }

    /**
     * Constructs a closed solid-of-revolution annular plate mesh around the X axis with:
     * - Real hollow Olympic 53mm center bore (starts at r = OLYMPIC_BORE_RADIUS)
     * - Recessed flat central web with planar circular UVs (0..1) on BOTH +X and -X faces
     * - Raised protective outer rubber bumper lip + chamfered edges
     */
    private static Mesh createAnnularPlateMesh(float R, float T) {
        float halfT = T * 0.5f;
        float recessX = halfT * 0.74f;
        float edgeChamferX = halfT * 0.80f;

        // Profile rings from inner bore out to outer edge on +X side, across outer tread, and back on -X side:
        // Each ring: {x, r}
        float[][] profile = {
                // +X face (inner hub -> recessed dish -> raised bumper rim -> chamfer)
                {recessX, OLYMPIC_BORE_RADIUS},
                {recessX, R * 0.81f},
                {halfT, R * 0.87f},
                {halfT, R * 0.96f},
                {edgeChamferX, R},
                // -X face (mirror across outer rubber tread)
                {-edgeChamferX, R},
                {-halfT, R * 0.96f},
                {-halfT, R * 0.87f},
                {-recessX, R * 0.81f},
                {-recessX, OLYMPIC_BORE_RADIUS}
        };

        int segs = RADIAL_SEGMENTS;
        int ringCount = profile.length;
        int stripCount = ringCount - 1;
        // Build distinct vertices per strip so sharp bevels & face normals stay crisp!
        int vertsPerStrip = (segs + 1) * 2;
        int totalVerts = stripCount * vertsPerStrip;
        int totalTris = stripCount * segs * 2;

        float[] pos = new float[totalVerts * 3];
        float[] norm = new float[totalVerts * 3];
        float[] uv = new float[totalVerts * 2];
        int[] indices = new int[totalTris * 3];

        int vCursor = 0;
        int iCursor = 0;

        for (int s = 0; s < stripCount; s++) {
            float x0 = profile[s][0];
            float r0 = profile[s][1];
            float x1 = profile[s + 1][0];
            float r1 = profile[s + 1][1];

            // Compute profile normal in (x, r) plane perpendicular to (dx, dr):
            // As s goes outward on +X face (dr > 0), outward normal is (+dr, -dx) normalized!
            float dx = x1 - x0;
            float dr = r1 - r0;
            float nxBase = dr;
            float nrBase = -dx;
            float nLen = FastMath.sqrt(nxBase * nxBase + nrBase * nrBase);
            if (nLen > 1e-6f) {
                nxBase /= nLen;
                nrBase /= nLen;
            }
            boolean isPosFace = (x0 >= 0f && x1 >= 0f);
            boolean isOuterTread = (Math.abs(r0 - R) < 1e-4f && Math.abs(r1 - R) < 1e-4f);

            int stripStart = vCursor;
            for (int i = 0; i <= segs; i++) {
                float theta = (i / (float) segs) * FastMath.TWO_PI;
                float sinT = FastMath.sin(theta);
                float cosT = FastMath.cos(theta);

                if (isOuterTread) {
                    // Sample clean uniform rubber border strip (avoids collinear UV warnings & rim streaking)
                    float uEdge = 0.02f + (i / (float) segs) * 0.04f;
                    writeRawVertex(pos, norm, uv, vCursor++, x0, r0 * sinT, r0 * cosT,
                            nxBase, nrBase * sinT, nrBase * cosT, uEdge, 0.02f);
                    writeRawVertex(pos, norm, uv, vCursor++, x1, r1 * sinT, r1 * cosT,
                            nxBase, nrBase * sinT, nrBase * cosT, uEdge, 0.06f);
                } else {
                    writePlateVertex(pos, norm, uv, vCursor++, x0, r0 * sinT, r0 * cosT,
                            nxBase, nrBase * sinT, nrBase * cosT, R, isPosFace);
                    writePlateVertex(pos, norm, uv, vCursor++, x1, r1 * sinT, r1 * cosT,
                            nxBase, nrBase * sinT, nrBase * cosT, R, isPosFace);
                }
            }

            for (int i = 0; i < segs; i++) {
                int a = stripStart + i * 2;
                int b = a + 1;
                int c = a + 2;
                int d = a + 3;
                // Winding matches outward normal (+X on +X face, outward radial on rim, -X on -X face)
                indices[iCursor++] = a;
                indices[iCursor++] = c;
                indices[iCursor++] = b;

                indices[iCursor++] = b;
                indices[iCursor++] = c;
                indices[iCursor++] = d;
            }
        }

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(pos));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(norm));
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2, BufferUtils.createFloatBuffer(uv));
        mesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(indices));
        mesh.updateBound();
        GymZoneBuilder.generateFastTangents(mesh);
        return mesh;
    }

    private static void writeRawVertex(float[] pos, float[] norm, float[] uv, int idx,
                                       float x, float y, float z,
                                       float nx, float ny, float nz,
                                       float u, float v) {
        pos[idx * 3] = x;
        pos[idx * 3 + 1] = y;
        pos[idx * 3 + 2] = z;
        norm[idx * 3] = nx;
        norm[idx * 3 + 1] = ny;
        norm[idx * 3 + 2] = nz;
        uv[idx * 2] = u;
        uv[idx * 2 + 1] = v;
    }

    private static void writePlateVertex(float[] pos, float[] norm, float[] uv, int idx,
                                         float x, float y, float z,
                                         float nx, float ny, float nz,
                                         float R, boolean isPosFace) {
        pos[idx * 3] = x;
        pos[idx * 3 + 1] = y;
        pos[idx * 3 + 2] = z;
        norm[idx * 3] = nx;
        norm[idx * 3 + 1] = ny;
        norm[idx * 3 + 2] = nz;
        // Planar circular UVs so embossed "25 KG" reads cleanly upright from both sides!
        float u = isPosFace ? (0.5f - z / (2f * R)) : (0.5f + z / (2f * R));
        float v = 0.5f + y / (2f * R);
        uv[idx * 2] = FastMath.clamp(u, 0.002f, 0.998f);
        uv[idx * 2 + 1] = FastMath.clamp(v, 0.002f, 0.998f);
    }

    /**
     * Machined brushed-steel center bushing lining the hollow 53mm center bore.
     */
    private static Mesh createHollowBushingMesh(float length) {
        float halfL = length * 0.5f;
        float rIn = OLYMPIC_BORE_RADIUS;
        float rOut = OLYMPIC_BORE_RADIUS + 0.011f;
        int segs = 24;

        // 4 surfaces: inner bore (facing inward), +X flange, -X flange, outer lip
        float[][] profile = {
                {-halfL, rIn},
                {halfL, rIn},
                {halfL, rOut},
                {-halfL, rOut},
                {-halfL, rIn}
        };
        int stripCount = 4;
        int vertsPerStrip = (segs + 1) * 2;
        float[] pos = new float[stripCount * vertsPerStrip * 3];
        float[] norm = new float[stripCount * vertsPerStrip * 3];
        float[] uv = new float[stripCount * vertsPerStrip * 2];
        int[] indices = new int[stripCount * segs * 6];

        int vc = 0;
        int ic = 0;
        for (int s = 0; s < stripCount; s++) {
            float x0 = profile[s][0];
            float r0 = profile[s][1];
            float x1 = profile[s + 1][0];
            float r1 = profile[s + 1][1];
            float dx = x1 - x0;
            float dr = r1 - r0;
            float nxBase = dr;
            float nrBase = -dx;
            float len = FastMath.sqrt(nxBase * nxBase + nrBase * nrBase);
            nxBase /= len;
            nrBase /= len;

            int base = vc;
            for (int i = 0; i <= segs; i++) {
                float theta = (i / (float) segs) * FastMath.TWO_PI;
                float sinT = FastMath.sin(theta);
                float cosT = FastMath.cos(theta);
                pos[vc * 3] = x0;
                pos[vc * 3 + 1] = r0 * sinT;
                pos[vc * 3 + 2] = r0 * cosT;
                norm[vc * 3] = nxBase;
                norm[vc * 3 + 1] = nrBase * sinT;
                norm[vc * 3 + 2] = nrBase * cosT;
                uv[vc * 2] = i / (float) segs;
                uv[vc * 2 + 1] = 0f;
                vc++;

                pos[vc * 3] = x1;
                pos[vc * 3 + 1] = r1 * sinT;
                pos[vc * 3 + 2] = r1 * cosT;
                norm[vc * 3] = nxBase;
                norm[vc * 3 + 1] = nrBase * sinT;
                norm[vc * 3 + 2] = nrBase * cosT;
                uv[vc * 2] = i / (float) segs;
                uv[vc * 2 + 1] = 1f;
                vc++;
            }
            for (int i = 0; i < segs; i++) {
                int a = base + i * 2;
                int b = a + 1;
                int c = a + 2;
                int d = a + 3;
                indices[ic++] = a;
                indices[ic++] = c;
                indices[ic++] = b;
                indices[ic++] = b;
                indices[ic++] = c;
                indices[ic++] = d;
            }
        }
        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(pos));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(norm));
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2, BufferUtils.createFloatBuffer(uv));
        mesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(indices));
        mesh.updateBound();
        GymZoneBuilder.generateFastTangents(mesh);
        return mesh;
    }

    /** Flat circular medallion disc facing +X or -X with clean planar upright UVs. */
    private static Mesh buildEndCapDiscX(float radius, boolean facePosX) {
        int segs = 16;
        float[] pos = new float[(segs + 2) * 3];
        float[] norm = new float[(segs + 2) * 3];
        float[] uv = new float[(segs + 2) * 2];
        int[] indices = new int[segs * 3];
        float nx = facePosX ? 1f : -1f;

        pos[0] = 0f; pos[1] = 0f; pos[2] = 0f;
        norm[0] = nx; norm[1] = 0f; norm[2] = 0f;
        uv[0] = 0.5f; uv[1] = 0.5f;

        for (int i = 0; i <= segs; i++) {
            float theta = (i / (float) segs) * FastMath.TWO_PI;
            float y = radius * FastMath.sin(theta);
            float z = radius * FastMath.cos(theta);
            int idx = i + 1;
            pos[idx * 3] = 0f;
            pos[idx * 3 + 1] = y;
            pos[idx * 3 + 2] = z;
            norm[idx * 3] = nx;
            norm[idx * 3 + 1] = 0f;
            norm[idx * 3 + 2] = 0f;
            uv[idx * 2] = facePosX ? (0.5f - z / (2f * radius)) : (0.5f + z / (2f * radius));
            uv[idx * 2 + 1] = 0.5f + y / (2f * radius);
        }
        for (int i = 0; i < segs; i++) {
            if (facePosX) {
                indices[i * 3] = 0;
                indices[i * 3 + 1] = i + 2;
                indices[i * 3 + 2] = i + 1;
            } else {
                indices[i * 3] = 0;
                indices[i * 3 + 1] = i + 1;
                indices[i * 3 + 2] = i + 2;
            }
        }
        Mesh m = new Mesh();
        m.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(pos));
        m.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(norm));
        m.setBuffer(VertexBuffer.Type.TexCoord, 2, BufferUtils.createFloatBuffer(uv));
        m.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(indices));
        m.updateBound();
        return m;
    }

    private static void addCylX(Node parent, String name, float radius, float length,
                                float x, float y, float z, Material mat, int radialSamples) {
        Cylinder cyl = new Cylinder(6, Math.max(radialSamples, 20), radius, length, true);
        if (mat != null && mat.getParam("NormalMap") != null) {
            GymZoneBuilder.generateFastTangents(cyl);
        }
        Geometry geo = new Geometry(name, cyl);
        geo.setLocalRotation(new Quaternion().fromAngleAxis(FastMath.HALF_PI, Vector3f.UNIT_Y));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        parent.attachChild(geo);
    }
}
