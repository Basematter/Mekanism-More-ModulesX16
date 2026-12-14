package org.shuangfa114.moremekasuitunits.util;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * 口渴数据访问层（1.20.1），同时兼容 Thirst Was Taken 与 Thirst Was Reclaimed。
 * <p>
 * 两者 modid 都是 {@code thirst}，但 Thirst Was Reclaimed 把包名从 {@code dev.ghen.thirst.*}
 * 换成了 {@code cn.mlus.thirst.*}（1.20.1 连 ModCapabilities 的兼容壳都没有），
 * 直接 import dev.ghen 的任何类都会在 TWR 环境下抛 NoClassDefFoundError。
 * <p>
 * 所以这里所有口渴相关类型都用反射获取，只调用两边一致的
 * {@code getThirst()} 与 {@code drink(Player,int,int)}。
 */
public final class ThirstAccess {
    private static final Capability<?> CAPABILITY;
    private static final Method GET_THIRST;
    private static final Method DRINK;
    private static final Method GET_CAPABILITY;
    private static final Method RESOLVE;
    private static final Method OR_ELSE;

    static {
        Capability<?> cap = null;
        Method get = null;
        Method drink = null;
        for (String modCap : new String[]{
                "dev.ghen.thirst.foundation.common.capability.ModCapabilities",
                "cn.mlus.thirst.foundation.common.capability.ModCapabilities"}) {
            try {
                Class<?> capClass = Class.forName(modCap, false, ThirstAccess.class.getClassLoader());
                Field field = capClass.getField("PLAYER_THIRST");
                Object value = field.get(null);
                if (!(value instanceof Capability<?> capability)) {
                    continue;
                }
                Class<?> thirstIface = Class.forName(
                        modCap.replace(".ModCapabilities", ".IThirst"), false,
                        ThirstAccess.class.getClassLoader());
                Method g = thirstIface.getMethod("getThirst");
                Method d;
                try {
                    d = thirstIface.getMethod("drink", Player.class, int.class, int.class);
                } catch (NoSuchMethodException ignored) {
                    d = thirstIface.getMethod("drink", int.class, int.class);
                }
                cap = capability;
                get = g;
                drink = d;
                break;
            } catch (Throwable ignored) {
            }
        }
        CAPABILITY = cap;
        GET_THIRST = get;
        DRINK = drink;

        Method getCapability = null;
        try {
            getCapability = ICapabilityProvider.class.getMethod("getCapability", Capability.class);
        } catch (Throwable ignored) {
        }
        GET_CAPABILITY = getCapability;

        Method resolve = null;
        Method orElse = null;
        try {
            Class<?> lazy = Class.forName("net.minecraftforge.common.util.LazyOptional",
                    false, ThirstAccess.class.getClassLoader());
            resolve = lazy.getMethod("resolve");
            orElse = Optional.class.getMethod("orElse", Object.class);
        } catch (Throwable ignored) {
        }
        RESOLVE = resolve;
        OR_ELSE = orElse;
    }

    private ThirstAccess() {
    }

    public static boolean isAvailable() {
        return CAPABILITY != null && GET_THIRST != null && DRINK != null
                && GET_CAPABILITY != null && RESOLVE != null && OR_ELSE != null;
    }

    private static Object getCapabilityData(Player player) {
        if (!isAvailable()) {
            return null;
        }
        try {
            Object lazy = GET_CAPABILITY.invoke(player, CAPABILITY);
            if (lazy == null) {
                return null;
            }
            Object optional = RESOLVE.invoke(lazy);
            if (optional == null) {
                return null;
            }
            return OR_ELSE.invoke(optional, (Object) null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 玩家当前口渴值；取不到时返回 -1。 */
    public static int getThirst(Player player) {
        Object data = getCapabilityData(player);
        if (data == null) {
            return -1;
        }
        try {
            return (Integer) GET_THIRST.invoke(data);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** 补充口渴值/解渴值。 */
    public static void drink(Player player, int thirst, int quenched) {
        Object data = getCapabilityData(player);
        if (data == null) {
            return;
        }
        try {
            if (DRINK.getParameterCount() == 3) {
                DRINK.invoke(data, player, thirst, quenched);
            } else {
                DRINK.invoke(data, thirst, quenched);
            }
        } catch (Throwable ignored) {
        }
    }
}
