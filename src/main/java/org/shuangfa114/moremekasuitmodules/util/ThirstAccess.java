package org.shuangfa114.moremekasuitmodules.util;

import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Supplier;

/**
 * 口渴数据访问层，同时兼容 Thirst Was Taken 与 Thirst Was Reclaimed。
 * <p>
 * 两者 modid 都是 {@code thirst}，但 Thirst Was Reclaimed 把 PlayerThirst 从
 * {@code dev.ghen.thirst.content.thirst} 搬到了 {@code cn.mlus.thirst.content.thirst}，
 * 只在老包名下保留了 ThirstHelper / ThirstComponent / ModAttachment 三个兼容壳，
 * {@code dev.ghen.thirst.content.thirst.PlayerThirst} 并不存在。
 * <p>
 * 直接引用老包路径会在 Thirst Was Reclaimed 环境下抛
 * {@code NoClassDefFoundError: dev/ghen/thirst/content/thirst/PlayerThirst}，
 * 所以这里所有口渴类型都通过反射解析，只调用两边一致的
 * {@code getThirst()} 与 {@code drink(int,int)}。
 */
public final class ThirstAccess {
    private static final Object ATTACHMENT_SUPPLIER;
    private static final Method GET_DATA;
    private static final Method GET_THIRST;
    private static final Method DRINK;

    static {
        Object supplier = null;
        for (String attachmentClass : new String[]{
                "dev.ghen.thirst.foundation.common.capability.ModAttachment",
                "cn.mlus.thirst.foundation.common.capability.ModAttachment"}) {
            try {
                Class<?> clazz = Class.forName(attachmentClass, false, ThirstAccess.class.getClassLoader());
                Object value = clazz.getField("PLAYER_THIRST").get(null);
                if (value instanceof Supplier<?>) {
                    supplier = value;
                    break;
                }
            } catch (Throwable ignored) {
            }
        }
        ATTACHMENT_SUPPLIER = supplier;

        Method getData = null;
        for (String holderClass : new String[]{
                "net.neoforged.neoforge.attachment.IAttachmentHolder",
                "net.minecraft.world.entity.player.Player"}) {
            try {
                Class<?> hc = Class.forName(holderClass, false, ThirstAccess.class.getClassLoader());
                getData = hc.getMethod("getData", Supplier.class);
                break;
            } catch (Throwable ignored) {
            }
        }
        GET_DATA = getData;

        Method getThirst = null;
        Method drink = null;
        if (supplier != null) {
            for (String className : new String[]{
                    "dev.ghen.thirst.content.thirst.PlayerThirst",
                    "cn.mlus.thirst.content.thirst.PlayerThirst"}) {
                try {
                    Class<?> clazz = Class.forName(className, false, ThirstAccess.class.getClassLoader());
                    Method g = clazz.getMethod("getThirst");
                    Method d = clazz.getMethod("drink", int.class, int.class);
                    getThirst = g;
                    drink = d;
                    break;
                } catch (Throwable ignored) {
                }
            }
        }
        GET_THIRST = getThirst;
        DRINK = drink;
    }

    private ThirstAccess() {
    }

    public static boolean isAvailable() {
        return ATTACHMENT_SUPPLIER != null && GET_DATA != null && GET_THIRST != null && DRINK != null;
    }

    /** 取玩家的口渴数据对象；不可用或取不到时返回 null。 */
    public static Object getData(Player player) {
        if (!isAvailable()) {
            return null;
        }
        try {
            return GET_DATA.invoke(player, ATTACHMENT_SUPPLIER);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 当前口渴值；取不到时返回 -1。 */
    public static int getThirst(Object data) {
        if (data == null || GET_THIRST == null) {
            return -1;
        }
        try {
            return (Integer) GET_THIRST.invoke(data);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    /** 补充口渴值/解渴值。 */
    public static void drink(Object data, int thirst, int quenched) {
        if (data == null || DRINK == null) {
            return;
        }
        try {
            DRINK.invoke(data, thirst, quenched);
        } catch (Throwable ignored) {
        }
    }
}
