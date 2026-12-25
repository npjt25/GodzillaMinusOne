package com.npjt25.godzillaminusone.client;

import com.npjt25.godzillaminusone.ClientConfig;
import com.npjt25.godzillaminusone.GodzillaMinusOne;
import com.npjt25.godzillaminusone.entity.ScriptClock;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Supplier;

/**
 * King Ghidorah's storm, for a shader pack that knows of it (Solas_G1_Ghidorah_Storm.zip): these, by name, as uniforms of any of its programs that
 * ask for them. All of them are 0 with no storm about, with enableGhidorahShaderIntegration off, or without the mod.
 * <ul>
 * <li>{@code float ghidorahStormActive}: 1 while there's a storm in the world the player's in;</li>
 * <li>{@code float ghidorahStormIntensity}: how much of it there is where they are (0 to 1; {@link StormAtmosphere});</li>
 * <li>{@code float ghidorahStormOpacity}, {@code float ghidorahStormRadius}, {@code vec3 ghidorahStormCenter}: how much of it has gathered, how wide it is
 * (blocks), and the middle of its underside, from the camera;</li>
 * <li>{@code float ghidorahLightningIntensity}: the light of its last bolt where they are (0 to 1);</li>
 * <li>{@code float ghidorahStormSky, ghidorahStormSunlight, ghidorahStormSun, ghidorahStormFog, ghidorahStormSaturation, ghidorahStormClouds}: the settings
 * of that name (king_ghidorah_storm_atmosphere).</li>
 * </ul>
 * Oculus has no way of its own for a mod to do this: it's done as Oculus's own uniforms are (mixin.shaders.WorldTimeUniformsMixin), by reflection, as
 * the mod isn't built with it. Whatever's wrong with that, there's only no storm in the shader pack.
 */
public final class ShaderStorm {
    private static boolean told;
    private static boolean asked;

    @FunctionalInterface
    private interface Number1 {
        float get(float partialTick);
    }

    /** Whether a shader pack's programs have been told of the storm (the in-game checks). */
    public static boolean told() {
        return told;
    }

    /** ...and whether any of them asked (each asks each frame, those with a use for it). */
    public static boolean asked() {
        return asked;
    }

    /** (Oculus) {@code uniforms}: one program's, as they're put together (a UniformHolder). */
    public static void tell(Object uniforms) {
        try {
            one(uniforms, "ghidorahStormActive", pt -> StormAtmosphere.storm() != null ? 1.0F : 0.0F);
            one(uniforms, "ghidorahStormIntensity", pt -> ClientConfig.ATMOSPHERE.get() ? StormAtmosphere.intensity(pt) : 0.0F);
            one(uniforms, "ghidorahStormOpacity", pt -> {
                StormClient.Seen s = StormAtmosphere.storm();
                return s == null || Minecraft.getInstance().level == null ? 0.0F : (float) s.storm.opacity(ScriptClock.now(Minecraft.getInstance().level, pt));
            });
            one(uniforms, "ghidorahStormRadius", pt -> StormAtmosphere.storm() == null ? 0.0F : (float) StormAtmosphere.storm().storm.radius);
            one(uniforms, "ghidorahLightningIntensity", pt -> ClientConfig.ATMOSPHERE.get() ? StormAtmosphere.lightning(pt) : 0.0F);
            one(uniforms, "ghidorahStormSky", pt -> ClientConfig.ATMOSPHERE_SKY.get().floatValue());
            one(uniforms, "ghidorahStormSunlight", pt -> ClientConfig.ATMOSPHERE_SUNLIGHT.get().floatValue());
            one(uniforms, "ghidorahStormSun", pt -> ClientConfig.ATMOSPHERE_SUN.get().floatValue());
            one(uniforms, "ghidorahStormFog", pt -> ClientConfig.ATMOSPHERE_FOG.get().floatValue());
            one(uniforms, "ghidorahStormSaturation", pt -> ClientConfig.ATMOSPHERE_SATURATION.get().floatValue());
            one(uniforms, "ghidorahStormClouds", pt -> ClientConfig.ATMOSPHERE_CLOUDS.get().floatValue());
            Vector3f centre = new Vector3f();
            add(uniforms, "uniform3f", "ghidorahStormCenter", () -> {
                StormClient.Seen s = StormAtmosphere.storm();
                if (s == null || !ClientConfig.SHADER_INTEGRATION.get()) {
                    return centre.set(0.0F, 0.0F, 0.0F);
                }
                float pt = Minecraft.getInstance().getFrameTime();
                Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
                return centre.set((float) (s.x(pt) - eye.x), (float) (s.base(pt) - eye.y), (float) (s.z(pt) - eye.z));
            });
            if (!told) {
                told = true;
                GodzillaMinusOne.LOGGER.info("The shader pack can ask about King Ghidorah's storm");
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (!told) {
                told = false;
                GodzillaMinusOne.LOGGER.warn("Shader packs can't be told about King Ghidorah's storm in this version of Oculus: {}", e.toString());
            }
        }
    }

    private static void one(Object uniforms, String name, Number1 what) throws ReflectiveOperationException {
        add(uniforms, "uniform1f", name, () -> {
            asked = true;
            return ClientConfig.SHADER_INTEGRATION.get() ? what.get(Minecraft.getInstance().getFrameTime()) : 0.0F;
        });
    }

    /** {@code uniforms.how(PER_FRAME, name, value)}, whichever kind of supplier it takes. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(Object uniforms, String how, String name, Supplier<Object> value) throws ReflectiveOperationException {
        for (Class<?> type = uniforms.getClass(); type != null; type = type.getSuperclass()) {
            for (Method m : type.getMethods()) {
                Class<?>[] takes = m.getParameterTypes();
                if (!m.getName().equals(how) || takes.length != 3 || !takes[0].isEnum() || takes[1] != String.class || !takes[2].isInterface()
                        || takes[2].getName().endsWith("IntSupplier")) {
                    continue;
                }
                InvocationHandler gives = (proxy, called, with) -> {
                    if (called.getDeclaringClass() == Object.class) {
                        return called.getName().equals("equals") ? proxy == with[0] : called.getName().equals("hashCode") ? System.identityHashCode(proxy) : (Object) name;
                    }
                    Object v = value.get();
                    Class<?> back = called.getReturnType();
                    return back == double.class ? (Object) ((Number) v).doubleValue() : v;
                };
                Object supplier = Proxy.newProxyInstance(takes[2].getClassLoader() != null ? takes[2].getClassLoader() : ShaderStorm.class.getClassLoader(),
                        new Class<?>[] {takes[2]}, gives);
                m.setAccessible(true);
                m.invoke(uniforms, Enum.valueOf((Class<Enum>) takes[0], "PER_FRAME"), name, supplier);
                return;
            }
        }
        throw new NoSuchMethodException(how);
    }

    private ShaderStorm() {
    }
}
