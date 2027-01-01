package com.irontitan.jme.env;

import com.jme3.environment.util.EnvMapUtils;
import com.jme3.light.LightProbe;
import com.jme3.light.SphereProbeArea;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.TextureCubeMap;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;

import java.nio.ByteBuffer;
import java.util.ArrayList;

/**
 * Phase 7 Dual True-HDR (RGBA16F) Prefiltered PBR Environment Probe Factory:
 * 1. Indoor Commercial Gym Probe: crisp HDR overhead linear LED bays (2.6x linear peak),
 *    warm reception/cafe lighting, cool clerestory windows, and realistic rubber floor bounce.
 * 2. Outdoor Street Workout Park Probe: bright afternoon azure sky zenith, directional HDR
 *    sun disc (3.8x linear peak), soft sunlit horizon haze, and courtyard concrete bounce.
 *
 * Precomputes true roughness-convolved HDR mip chains across 128x128 cubemap faces so
 * polished chrome reflects crisp HDR architectural highlights while matte rubber/powder-coat
 * receives rich smooth diffuse-rough environmental reflections.
 */
public final class GymEnvironmentProbeFactory {

    @FunctionalInterface
    private interface RadianceSampler {
        void sample(Vector3f dir, float roughness, Vector3f outRgb);
    }

    private static final int FACE_SIZE = 128;

    private GymEnvironmentProbeFactory() {
    }

    /** Primary Indoor Commercial Bodybuilding Gym HDR LightProbe. */
    public static LightProbe createCommercialGymProbe() {
        return buildHdrProbe(
                new Vector3f(0f, 2.4f, 0f),
                new Vector3f(0f, 2.4f, 0.2f),
                22.8f,
                GymEnvironmentProbeFactory::sampleIndoorGymRadiance
        );
    }

    /** Dedicated Outdoor Street Workout Courtyard Daylight HDR LightProbe. */
    public static LightProbe createOutdoorParkProbe() {
        return buildHdrProbe(
                new Vector3f(-3.5f, 4.2f, -18.5f),
                new Vector3f(-3.5f, 4.2f, -19.0f),
                18.5f,
                GymEnvironmentProbeFactory::sampleOutdoorParkRadiance
        );
    }

    private static LightProbe buildHdrProbe(Vector3f position,
                                            Vector3f areaCenter,
                                            float areaRadius,
                                            RadianceSampler sampler) {
        // Compute SH irradiance from base HDR cubemap (32x32 is plenty accurate and ultra-fast for L2 SH)
        int shSize = 32;
        Image[] shFaces = new Image[6];
        for (int face = 0; face < 6; face++) {
            shFaces[face] = buildSingleMipFace(face, shSize, 0f, sampler);
        }
        TextureCubeMap shCube = EnvMapUtils.makeCubeMap(
                shFaces[0], shFaces[1], shFaces[2], shFaces[3], shFaces[4], shFaces[5], Image.Format.RGBA16F);
        Vector3f[] sh = EnvMapUtils.getSphericalHarmonicsCoefficents(shCube);
        EnvMapUtils.prepareShCoefs(sh);

        // Compute mip chain sizes for FACE_SIZE (128 -> 64 -> 32 -> 16 -> 8 -> 4 -> 2 -> 1 = 8 levels)
        int mipLevels = 1 + (int) Math.round(Math.log(FACE_SIZE) / Math.log(2.0));
        int[] mipSizes = new int[mipLevels];
        int totalBytesPerFace = 0;
        for (int m = 0; m < mipLevels; m++) {
            int s = Math.max(1, FACE_SIZE >> m);
            mipSizes[m] = s * s * 8; // RGBA16F = 4 * 2 bytes = 8 bytes/pixel
            totalBytesPerFace += mipSizes[m];
        }

        // Generate roughness-prefiltered HDR mip chain for all 6 cubemap faces
        ArrayList<ByteBuffer> faceBuffers = new ArrayList<>(6);
        Vector3f dir = new Vector3f();
        Vector3f rgb = new Vector3f();
        for (int face = 0; face < 6; face++) {
            ByteBuffer faceBuf = BufferUtils.createByteBuffer(totalBytesPerFace);
            for (int m = 0; m < mipLevels; m++) {
                int s = Math.max(1, FACE_SIZE >> m);
                float roughness = (mipLevels <= 1) ? 0f : (m / (float) (mipLevels - 1));
                for (int y = 0; y < s; y++) {
                    float v = ((y + 0.5f) / s) * 2f - 1f;
                    for (int x = 0; x < s; x++) {
                        float u = ((x + 0.5f) / s) * 2f - 1f;
                        faceToDirection(face, u, v, dir);
                        dir.normalizeLocal();
                        sampler.sample(dir, roughness, rgb);
                        putHalf(faceBuf, rgb.x);
                        putHalf(faceBuf, rgb.y);
                        putHalf(faceBuf, rgb.z);
                        putHalf(faceBuf, 1.0f);
                    }
                }
            }
            faceBuf.flip();
            faceBuffers.add(faceBuf);
        }

        Image cubeImage = new Image(Image.Format.RGBA16F, FACE_SIZE, FACE_SIZE, 0, faceBuffers, mipSizes, ColorSpace.Linear);
        TextureCubeMap cubeMap = new TextureCubeMap(cubeImage);
        cubeMap.setMagFilter(Texture.MagFilter.Bilinear);
        cubeMap.setMinFilter(Texture.MinFilter.Trilinear);
        cubeMap.setWrap(Texture.WrapMode.EdgeClamp);

        LightProbe probe = new LightProbe();
        probe.setPosition(position);
        probe.setAreaType(LightProbe.AreaType.Spherical);
        if (probe.getArea() instanceof SphereProbeArea sphere) {
            sphere.setCenter(areaCenter);
            sphere.setRadius(areaRadius);
        }
        probe.setPrefilteredMap(cubeMap);
        probe.setShCoeffs(sh);
        probe.setNbMipMaps(mipLevels);
        probe.setReady(true);
        return probe;
    }

    private static Image buildSingleMipFace(int face, int size, float roughness, RadianceSampler sampler) {
        ByteBuffer buf = BufferUtils.createByteBuffer(size * size * 8);
        Vector3f dir = new Vector3f();
        Vector3f rgb = new Vector3f();
        for (int y = 0; y < size; y++) {
            float v = ((y + 0.5f) / size) * 2f - 1f;
            for (int x = 0; x < size; x++) {
                float u = ((x + 0.5f) / size) * 2f - 1f;
                faceToDirection(face, u, v, dir);
                dir.normalizeLocal();
                sampler.sample(dir, roughness, rgb);
                putHalf(buf, rgb.x);
                putHalf(buf, rgb.y);
                putHalf(buf, rgb.z);
                putHalf(buf, 1.0f);
            }
        }
        buf.flip();
        return new Image(Image.Format.RGBA16F, size, size, buf, null, ColorSpace.Linear);
    }

    /**
     * Physically analytical HDR indoor commercial bodybuilding gym environment radiance.
     * Smoothly broadens specular LED bays & window highlights as mip roughness increases (GGX approximation).
     */
    private static void sampleIndoorGymRadiance(Vector3f dir, float roughness, Vector3f out) {
        float sharpness = 1.0f - roughness * 0.88f;
        float r, g, b;

        if (dir.y > 0.16f) {
            // Architectural dark ceiling deck with crisp HDR overhead linear LED bay fixtures
            float gx = FastMath.abs(FastMath.sin(dir.x * 8.5f));
            float gz = FastMath.abs(FastMath.cos(dir.z * 4.8f));
            float edgeLo = FastMath.interpolateLinear(roughness, 0.86f, 0.40f);
            float edgeHi = FastMath.interpolateLinear(roughness, 0.96f, 0.99f);
            float stripX = smoothstep(edgeLo, edgeHi, gx);
            float stripZ = smoothstep(0.28f, 0.65f, gz);
            float ledIntensity = stripX * stripZ * FastMath.interpolateLinear(roughness, 2.55f, 0.62f);

            // Subtle warm reception/cafe spots toward -Z and +Z
            float warmMix = FastMath.clamp((Math.abs(dir.z) - 0.35f) * 1.4f, 0f, 1f);
            r = 0.15f + ledIntensity * (1.02f + warmMix * 0.12f);
            g = 0.16f + ledIntensity * (0.98f + warmMix * 0.02f);
            b = 0.19f + ledIntensity * (0.94f - warmMix * 0.14f);
        } else if (dir.y < -0.14f) {
            // Dark speckled rubber gym floor bounce with subtle wood lounge warmth near center
            float t = FastMath.clamp(-dir.y, 0f, 1f);
            float woodWarm = (dir.z > 0.15f && Math.abs(dir.x) < 0.45f) ? 0.06f : 0f;
            r = FastMath.interpolateLinear(t, 0.17f, 0.085f) + woodWarm;
            g = FastMath.interpolateLinear(t, 0.18f, 0.090f) + woodWarm * 0.65f;
            b = FastMath.interpolateLinear(t, 0.21f, 0.105f);
        } else {
            // Horizon: dark concrete/slate gym walls, bright cool clerestory windows on East/West,
            // and warm acoustic walnut slat glow on Reception (-Z) wall
            float winBandY = smoothstep(0.05f - roughness * 0.15f, 0.13f, dir.y)
                    * (1.0f - smoothstep(0.21f, 0.27f + roughness * 0.15f, dir.y));
            float winSide = smoothstep(0.42f, 0.72f, Math.abs(dir.x));
            float windowHdr = winBandY * winSide * FastMath.interpolateLinear(roughness, 1.45f, 0.42f);

            float warmWall = smoothstep(-0.35f, -0.78f, dir.z) * 0.16f;
            float baseWall = 0.17f + 0.05f * sharpness;
            r = baseWall + windowHdr * 0.86f + warmWall;
            g = baseWall + 0.01f + windowHdr * 0.94f + warmWall * 0.68f;
            b = baseWall + 0.035f + windowHdr * 1.08f + warmWall * 0.25f;
        }

        // Smooth ambient floor-to-horizon continuity on higher roughness mips
        float ambMix = roughness * roughness * 0.42f;
        out.set(
                FastMath.interpolateLinear(ambMix, r, 0.34f),
                FastMath.interpolateLinear(ambMix, g, 0.35f),
                FastMath.interpolateLinear(ambMix, b, 0.38f)
        );
    }

    /**
     * Physically analytical HDR outdoor afternoon sunlit park sky & sun disc environment radiance.
     */
    private static void sampleOutdoorParkRadiance(Vector3f dir, float roughness, Vector3f out) {
        // Sun direction opposite to keyLight (-0.34, -0.88, -0.28)
        float sunDot = FastMath.clamp(dir.x * 0.34f + dir.y * 0.88f + dir.z * 0.28f, 0f, 1f);
        float sunExp = FastMath.interpolateLinear(roughness, 96f, 4f);
        float sunPeak = FastMath.interpolateLinear(roughness, 3.60f, 0.55f);
        float sunGlow = FastMath.pow(sunDot, sunExp) * sunPeak + FastMath.pow(sunDot, 5f) * 0.28f;

        float r, g, b;
        if (dir.y >= 0f) {
            float zen = FastMath.pow(dir.y, 0.55f);
            // Warm atmospheric horizon -> crisp azure zenith sky
            r = FastMath.interpolateLinear(zen, 0.86f, 0.26f) + sunGlow * 1.05f;
            g = FastMath.interpolateLinear(zen, 0.90f, 0.54f) + sunGlow * 0.96f;
            b = FastMath.interpolateLinear(zen, 0.94f, 0.96f) + sunGlow * 0.80f;
        } else {
            // Outdoor EPDM rubber / concrete courtyard bounce
            float t = FastMath.clamp(-dir.y, 0f, 1f);
            r = FastMath.interpolateLinear(t, 0.42f, 0.16f);
            g = FastMath.interpolateLinear(t, 0.44f, 0.17f);
            b = FastMath.interpolateLinear(t, 0.48f, 0.19f);
        }

        float ambMix = roughness * roughness * 0.35f;
        out.set(
                FastMath.interpolateLinear(ambMix, r, 0.54f),
                FastMath.interpolateLinear(ambMix, g, 0.60f),
                FastMath.interpolateLinear(ambMix, b, 0.68f)
        );
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float t = FastMath.clamp((x - edge0) / Math.max(1e-5f, edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static void putHalf(ByteBuffer buf, float val) {
        short h = FastMath.convertFloatToHalf(Math.max(0f, Math.min(16.0f, val)));
        buf.putShort(h);
    }

    private static void faceToDirection(int face, float u, float v, Vector3f out) {
        switch (face) {
            case 0 -> out.set(1f, -v, -u);   // +X
            case 1 -> out.set(-1f, -v, u);   // -X
            case 2 -> out.set(u, 1f, v);     // +Y
            case 3 -> out.set(u, -1f, -v);   // -Y
            case 4 -> out.set(u, -v, 1f);    // +Z
            default -> out.set(-u, -v, -1f); // -Z
        }
    }
}
