package com.irontitan.jme;

import com.irontitan.jme.env.GymArchitectureBuilder;
import com.irontitan.jme.env.GymDetailsBuilder;
import com.irontitan.jme.env.GymEquipmentBuilder;
import com.irontitan.jme.env.GymFacilityBuilder;
import com.irontitan.jme.env.GymMaterialLibrary;
import com.irontitan.jme.env.PlanarMirrorSystem;
import com.irontitan.jme.env.StreetWorkoutBuilder;
import com.jme3.asset.AssetManager;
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
import jme3tools.optimize.GeometryBatchFactory;

import java.nio.FloatBuffer;
import java.util.List;

/**
 * Master Gym Environment Orchestrator (Phases 2-5).
 * Coordinates modular architectural, equipment, reception/cafe/locker facility, small-detail,
 * outdoor street workout courtyard, and real-time planar mirror builders.
 */
public class GymZoneBuilder {

    private final GymMaterialLibrary materials;
    private final GymArchitectureBuilder architectureBuilder;
    private final GymEquipmentBuilder equipmentBuilder;
    private final GymFacilityBuilder facilityBuilder;
    private final GymDetailsBuilder detailsBuilder;
    private final StreetWorkoutBuilder streetWorkoutBuilder;

    public GymZoneBuilder(AssetManager assetManager) {
        this.materials = new GymMaterialLibrary(assetManager);
        this.architectureBuilder = new GymArchitectureBuilder(assetManager, materials);
        this.equipmentBuilder = new GymEquipmentBuilder(materials);
        this.facilityBuilder = new GymFacilityBuilder(assetManager, materials);
        this.detailsBuilder = new GymDetailsBuilder(materials);
        this.streetWorkoutBuilder = new StreetWorkoutBuilder(assetManager, materials);
    }

    /** Convert 2D pixel X (0..1800) to 3D world X (-18..+18). */
    public static float toWorldX(float x2d) {
        return x2d / 50.0f - 18.0f;
    }

    /** Convert 2D pixel Y (0..1160) to 3D world Z (-11.6..+11.6). */
    public static float toWorldZ(float y2d) {
        return y2d / 50.0f - 11.6f;
    }

    public Node buildAllZones(AssetManager assetManager) {
        Node zonesRoot = new Node("GymZones");

        Node arch = architectureBuilder.buildArchitecture();
        // Batch static architectural sub-nodes independently so Ceiling keeps ShadowMode.Off & Floors keep Receive!
        Node fansHolder = new Node("DynamicCeilingFans");
        for (Node rotor : architectureBuilder.getCeilingFanRotors()) {
            if (rotor.getParent() != null) {
                Node fan = rotor.getParent();
                fan.removeFromParent();
                fansHolder.attachChild(fan);
            }
        }
        for (var child : arch.getChildren()) {
            if (child instanceof Node subNode) {
                var savedShadow = subNode.getShadowMode();
                ensureTangentsForNormalMaps(subNode);
                // Keep posters & wall signage unbatched so per-face ShadowMode.Off, exact transforms, and crisp bounds stay intact!
                if (!"GymSignageAndPosters".equals(subNode.getName())) {
                    GeometryBatchFactory.optimize(subNode);
                }
                subNode.setShadowMode(savedShadow);
            }
        }
        ensureTangentsForNormalMaps(fansHolder);
        fansHolder.setShadowMode(ShadowMode.Off); // Prevent distracting giant X ceiling-fan shadow across gym floor
        zonesRoot.attachChild(arch);
        zonesRoot.attachChild(fansHolder);
        if (architectureBuilder.getEntranceDoorDynamicNode() != null) {
            ensureTangentsForNormalMaps(architectureBuilder.getEntranceDoorDynamicNode());
            zonesRoot.attachChild(architectureBuilder.getEntranceDoorDynamicNode());
        }

        // Equipment node stays unbatched for dynamic interactive stations (BarbellGroup, BagPivot, DBHigh_*)
        Node equip = equipmentBuilder.buildAllEquipment();
        // Batch static non-interactive commercial machines to slash draw calls while keeping interactive stations
        // (Bench_1/2, SquatRack_1/2, DumbbellRack_1/2, DeadliftPlatform_1, HeavyBag_1/2, PlateTree_1/2) dynamic!
        String[] staticMachineNames = {
                "LatPulldown_1", "SeatedCableRow_1", "ChestPressMachine_1",
                "CableCrossover_1", "LegPressMachine_1", "LegExtensionMachine_1", "SmithMachine_1",
                "ShoulderPressMachine_1", "PlateTree_3", "PlateTree_4",
                "KettlebellRack_1", "AdjustableBench_1", "AdjustableBench_2",
                "EllipticalTrainer_1", "SparringRing"
        };
        Node staticMachines = new Node("BatchedStaticMachines");
        for (String name : staticMachineNames) {
            var child = equip.getChild(name);
            if (child != null) {
                child.removeFromParent();
                staticMachines.attachChild(child);
            }
        }
        ensureTangentsForNormalMaps(equip);
        ensureTangentsForNormalMaps(staticMachines);
        GeometryBatchFactory.optimize(staticMachines);
        zonesRoot.attachChild(equip);
        zonesRoot.attachChild(staticMachines);

        // Batch static Reception & Locker Room architecture/furniture cleanly (preserve ShadowMode.Off on signage faces!)
        Node facilities = facilityBuilder.buildFacilities();
        ensureTangentsForNormalMaps(facilities);
        GeometryBatchFactory.optimize(facilities);
        preserveSignageShadowMode(facilities);
        zonesRoot.attachChild(facilities);

        // Small details (keep live wall clocks dynamic!)
        Node details = detailsBuilder.buildSmallDetails();
        ensureTangentsForNormalMaps(details);
        zonesRoot.attachChild(details);

        // Phase 5 Outdoor Street Workout Courtyard (batch static park geometry cleanly!)
        Node outdoorPark = streetWorkoutBuilder.buildStreetWorkoutPark();
        Node parkEnv = (Node) outdoorPark.getChild("OutdoorPerimeter");
        if (parkEnv != null) {
            Node skyNode = (Node) parkEnv.getChild("OutdoorSkyCyclorama");
            if (skyNode != null) {
                skyNode.removeFromParent();
                zonesRoot.attachChild(skyNode);
            }
            ensureTangentsForNormalMaps(parkEnv);
            GeometryBatchFactory.optimize(parkEnv);
            preserveSignageShadowMode(parkEnv);
        }
        ensureTangentsForNormalMaps(outdoorPark);
        zonesRoot.attachChild(outdoorPark);
        return zonesRoot;
    }

    /**
     * Generates valid, zero-warning O(N) vertex tangent frames for every Geometry whose PBR material
     * uses a NormalMap and lacks a Tangent buffer (fast, never duplicates vertices, handles cylinder caps cleanly).
     */
    public static void ensureTangentsForNormalMaps(Spatial root) {
        if (root == null) {
            return;
        }
        java.util.IdentityHashMap<Mesh, Boolean> processed = new java.util.IdentityHashMap<>();
        root.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && geo.getMaterial() != null && geo.getMesh() != null) {
                if (geo.getMaterial().getParam("NormalMap") != null) {
                    Mesh mesh = geo.getMesh();
                    if (mesh.getBuffer(VertexBuffer.Type.Tangent) == null && processed.put(mesh, Boolean.TRUE) == null) {
                        generateFastTangents(mesh);
                    }
                }
            }
        });
    }

    /** Ultra-fast, zero-warning MikkTSpace-compatible UV-gradient tangent generator with safe fallback. */
    public static void generateFastTangents(Mesh mesh) {
        VertexBuffer posVb = mesh.getBuffer(VertexBuffer.Type.Position);
        VertexBuffer normVb = mesh.getBuffer(VertexBuffer.Type.Normal);
        if (posVb == null || normVb == null) {
            return;
        }
        int n = mesh.getVertexCount();
        if (n <= 0) {
            return;
        }
        FloatBuffer pos = (FloatBuffer) posVb.getDataReadOnly();
        FloatBuffer norm = (FloatBuffer) normVb.getDataReadOnly();
        VertexBuffer uvVb = mesh.getBuffer(VertexBuffer.Type.TexCoord);
        FloatBuffer uv = uvVb != null ? (FloatBuffer) uvVb.getDataReadOnly() : null;
        IndexBuffer idx = mesh.getIndexBuffer();

        float[] tx = new float[n];
        float[] ty = new float[n];
        float[] tz = new float[n];

        if (uv != null && idx != null && mesh.getMode() == Mesh.Mode.Triangles) {
            int triCount = idx.size() / 3;
            for (int t = 0; t < triCount; t++) {
                int i0 = idx.get(t * 3);
                int i1 = idx.get(t * 3 + 1);
                int i2 = idx.get(t * 3 + 2);
                if (i0 >= n || i1 >= n || i2 >= n) continue;

                float du1 = uv.get(i1 * 2) - uv.get(i0 * 2);
                float dv1 = uv.get(i1 * 2 + 1) - uv.get(i0 * 2 + 1);
                float du2 = uv.get(i2 * 2) - uv.get(i0 * 2);
                float dv2 = uv.get(i2 * 2 + 1) - uv.get(i0 * 2 + 1);
                float det = du1 * dv2 - du2 * dv1;
                if (Math.abs(det) < 1e-6f) continue;

                float inv = 1f / det;
                float ex1 = pos.get(i1 * 3) - pos.get(i0 * 3);
                float ey1 = pos.get(i1 * 3 + 1) - pos.get(i0 * 3 + 1);
                float ez1 = pos.get(i1 * 3 + 2) - pos.get(i0 * 3 + 2);
                float ex2 = pos.get(i2 * 3) - pos.get(i0 * 3);
                float ey2 = pos.get(i2 * 3 + 1) - pos.get(i0 * 3 + 1);
                float ez2 = pos.get(i2 * 3 + 2) - pos.get(i0 * 3 + 2);

                float fx = (dv2 * ex1 - dv1 * ex2) * inv;
                float fy = (dv2 * ey1 - dv1 * ey2) * inv;
                float fz = (dv2 * ez1 - dv1 * ez2) * inv;

                tx[i0] += fx; ty[i0] += fy; tz[i0] += fz;
                tx[i1] += fx; ty[i1] += fy; tz[i1] += fz;
                tx[i2] += fx; ty[i2] += fy; tz[i2] += fz;
            }
        }

        FloatBuffer tanBuf = BufferUtils.createFloatBuffer(n * 4);
        Vector3f nv = new Vector3f();
        Vector3f tv = new Vector3f();
        for (int i = 0; i < n; i++) {
            nv.set(norm.get(i * 3), norm.get(i * 3 + 1), norm.get(i * 3 + 2));
            if (nv.lengthSquared() < 1e-6f) {
                nv.set(0f, 1f, 0f);
            } else {
                nv.normalizeLocal();
            }
            tv.set(tx[i], ty[i], tz[i]);
            float dot = tv.dot(nv);
            tv.subtractLocal(nv.x * dot, nv.y * dot, nv.z * dot);
            if (tv.lengthSquared() < 1e-6f) {
                Vector3f ref = (Math.abs(nv.y) < 0.92f) ? Vector3f.UNIT_Y : Vector3f.UNIT_X;
                ref.cross(nv, tv);
            }
            tv.normalizeLocal();
            tanBuf.put(tv.x).put(tv.y).put(tv.z).put(1f);
        }
        tanBuf.flip();
        mesh.setBuffer(VertexBuffer.Type.Tangent, 4, tanBuf);
    }

    /**
     * Installs real-time planar commercial mirrors across Free Weights, East Lifting Area,
     * the freestanding Physique Mirror station, and the Locker Room grooming vanity.
     */
    public void installPlanarMirrors(PlanarMirrorSystem mirrorSystem) {
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;

        // 1. Large 3-panel Free Weight Wall Mirror (West Wall behind Benches & Adjustable Bench)
        mirrorSystem.addMirror(
                "FreeWeightWallMirror",
                5.40f, 2.10f,
                -halfW + 0.06f, 1.52f, -7.85f,
                FastMath.HALF_PI,
                materials.anodizedTrim, materials.ledNeutralWhite, 3, 36f
        );

        // 2. Large 3-panel East Strength & Dumbbell Wall Mirror (East Wall behind Cable Crossover & Dumbbell Rack #2)
        mirrorSystem.addMirror(
                "EastStrengthWallMirror",
                4.60f, 2.10f,
                halfW - 0.06f, 1.52f, -7.80f,
                -FastMath.HALF_PI,
                materials.anodizedTrim, materials.ledNeutralWhite, 3, 34f
        );

        // 3. Upgraded Freestanding Physique Posing Mirror (exact legacy PhysiqueMirror_1 coordinates!)
        mirrorSystem.addMirror(
                "PhysiqueMirror_1",
                2.15f, 2.05f,
                toWorldX(955), 1.12f, toWorldZ(725),
                0f,
                materials.anodizedTrim, materials.ledWarmAccent, 1, 30f
        );

        // 4. Locker Room Grooming Vanity Mirror (South Wall above dual ceramic sinks)
        mirrorSystem.addMirror(
                "LockerVanityMirror",
                3.05f, 1.38f,
                0.30f, 1.88f, halfD - 0.06f,
                FastMath.PI,
                materials.brushedBrassTrim, materials.ledWarmAccent, 2, 24f
        );

        // 5. Phase 8 Dedicated Full-Length Locker Room Bodybuilding Posing Mirror (South-East bay, head-to-toe!)
        mirrorSystem.addMirror(
                "LockerPosingMirror",
                1.76f, 2.18f,
                4.14f, 1.16f, halfD - 0.06f,
                FastMath.PI,
                materials.anodizedTrim, materials.ledWarmAccent, 1, 24f
        );
    }

    /** Ensures batched signage faces keep ShadowMode.Off so shadow filters never darken or flicker signage typography. */
    private static void preserveSignageShadowMode(Spatial root) {
        if (root == null) {
            return;
        }
        root.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && geo.getMaterial() != null) {
                var colorParam = geo.getMaterial().getTextureParam("ColorMap");
                if (colorParam != null && colorParam.getTextureValue() != null) {
                    String texName = colorParam.getTextureValue().getName();
                    if (texName != null && texName.startsWith("Signage_")) {
                        geo.setShadowMode(ShadowMode.Off);
                    }
                }
            }
        });
    }

    public GymMaterialLibrary getMaterials() {
        return materials;
    }

    public List<Node> getCeilingFanRotors() {
        return architectureBuilder.getCeilingFanRotors();
    }

    public GymDetailsBuilder getDetailsBuilder() {
        return detailsBuilder;
    }

    public void setEntranceDoorOpenAmount(float open01) {
        architectureBuilder.setEntranceDoorOpenAmount(open01);
    }
}
