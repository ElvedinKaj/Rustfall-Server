package rustfall;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.logging.Logger;

final class SniperZoom {
    private static final Logger LOG = Logger.getLogger("RustfallCore");
    private static final long REFRESH_NS = 250000000L;
    private static final Map<Object, SniperZoom.Active> ACTIVE = new WeakHashMap<>();
    private static SniperZoom.Bridge bridge;
    private static boolean unsupported;
    private static boolean warnedPacket;
    private static boolean warnedRestore;

    static boolean sniper(double var0) {
        return var0 == 1.95 || var0 == 6.0 || var0 == 10.0;
    }

    static double legacy(double var0) {
        return var0 == 1.95 ? -0.6 : (var0 == 6.0 ? -0.9 : -0.97);
    }

    static float packetWalkSpeed(double var0, double var2, boolean var4) {
        if (sniper(var2) && Double.isFinite(var0) && !(var0 <= 1.0E-6)) {
            double d0 = 2.0 / var2 / (var4 ? 1.1 : 1.0) - 1.0;
            float f = (float)(var0 / d0);
            if (Float.isFinite(f) && f != 0.0F) {
                return f;
            } else {
                throw new IllegalArgumentException("Nonfinite scope speed");
            }
        } else {
            throw new IllegalArgumentException("Unsupported scope speed");
        }
    }

    static double translate(Object var0, double var1) {
        if (!sniper(var1)) {
            restore(var0);
            return var1;
        }

        if (unsupported) {
            restore(var0);
            return legacy(var1);
        }

        long i = System.nanoTime();
        SniperZoom.Active sniperzoom$active = ACTIVE.get(var0);
        if (sniperzoom$active != null && sniperzoom$active.level() == var1 && i - sniperzoom$active.time() < 250000000L) {
            return 0.0;
        }

        if (bridge == null) {
            try {
                bridge = new SniperZoom.Bridge(var0);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError reflectiveoperationexception) {
                unsupported = true;
                LOG.warning("Sniper packet zoom unavailable; using original ADS zoom: " + reflectiveoperationexception);
                return legacy(var1);
            }
        }

        try {
            bridge.sendZoom(var0, var1);
            ACTIVE.put(var0, new SniperZoom.Active(var1, i));
            return 0.0;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError reflectiveoperationexception1) {
            if (!warnedPacket) {
                LOG.warning("Sniper zoom packet failed; using original ADS zoom when needed: " + reflectiveoperationexception1);
                warnedPacket = true;
            }

            restore(var0);
            return legacy(var1);
        }
    }

    private static void restore(Object var0) {
        if (!ACTIVE.isEmpty() && ACTIVE.containsKey(var0)) {
            try {
                bridge.restore(var0);
                ACTIVE.remove(var0);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError reflectiveoperationexception1) {
                try {
                    bridge.resync(var0);
                    ACTIVE.remove(var0);
                    return;
                } catch (ReflectiveOperationException | RuntimeException | LinkageError reflectiveoperationexception) {
                    if (!warnedRestore) {
                        LOG.warning("Sniper zoom restore will be retried on the next ADS cleanup: " + reflectiveoperationexception);
                        warnedRestore = true;
                    }
                }
            }
        }
    }

    private record Active(double level, long time) {
    }

    private static final class Bridge {
        final Method handle;
        final Method abilities;
        final Method pack;
        final Method apply;
        final Method setWalk;
        final Method send;
        final Method getAttribute;
        final Method attrValue;
        final Field connection;
        final Field flying;
        final Object movementAttribute;
        final Constructor<?> newAbilities;
        final Constructor<?> newPacket;
        final Method resync;

        Bridge(Object var1) throws ReflectiveOperationException {
            Class oclass = var1.getClass();
            this.handle = oclass.getMethod("getHandle");
            Class oclass1 = Class.forName("net.minecraft.server.level.ServerPlayer");
            Class oclass2 = Class.forName("net.minecraft.world.entity.player.Abilities");
            Class oclass3 = Class.forName("net.minecraft.network.protocol.Packet");
            Class oclass4 = Class.forName("net.minecraft.network.protocol.game.ClientboundPlayerAbilitiesPacket");
            Class oclass5 = Class.forName("org.bukkit.attribute.Attribute");
            Class oclass6 = Class.forName("org.bukkit.attribute.AttributeInstance");
            Class oclass7 = Class.forName("org.bukkit.attribute.Attributable");
            this.abilities = oclass1.getMethod("getAbilities");
            this.connection = oclass1.getField("connection");
            this.pack = oclass2.getMethod("pack");
            this.apply = oclass2.getMethod("apply", this.pack.getReturnType());
            this.setWalk = oclass2.getMethod("setWalkingSpeed", float.class);
            this.flying = oclass2.getField("flying");
            this.newAbilities = oclass2.getConstructor();
            this.newPacket = oclass4.getConstructor(oclass2);
            this.send = this.connection.getType().getMethod("send", oclass3);
            this.resync = oclass1.getMethod("onUpdateAbilities");
            this.movementAttribute = oclass5.getField("MOVEMENT_SPEED").get(null);
            this.getAttribute = oclass7.getMethod("getAttribute", oclass5);
            this.attrValue = oclass6.getMethod("getValue");
        }

        void sendZoom(Object var1, double var2) throws ReflectiveOperationException {
            Object object = this.handle.invoke(var1);
            Object object1 = this.abilities.invoke(object);
            Object object2 = this.getAttribute.invoke(var1, this.movementAttribute);
            if (object2 == null) {
                throw new IllegalStateException("No movement attribute");
            }

            double d0 = ((Number)this.attrValue.invoke(object2)).doubleValue();
            Object object3 = this.newAbilities.newInstance();
            this.apply.invoke(object3, this.pack.invoke(object1));
            this.setWalk.invoke(object3, SniperZoom.packetWalkSpeed(d0, var2, this.flying.getBoolean(object1)));
            this.send.invoke(this.connection.get(object), this.newPacket.newInstance(object3));
        }

        void restore(Object var1) throws ReflectiveOperationException {
            Object object = this.handle.invoke(var1);
            this.send.invoke(this.connection.get(object), this.newPacket.newInstance(this.abilities.invoke(object)));
        }

        void resync(Object var1) throws ReflectiveOperationException {
            this.resync.invoke(this.handle.invoke(var1));
        }
    }
}
