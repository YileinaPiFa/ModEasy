package com.ylnpf.ezmodopt.mixin;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.memory.OmniOcularTooltipCache;
import me.exz.omniocular.waila.JSEngine;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.w3c.dom.Node;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

@Mixin(value = JSEngine.class, remap = false)
public abstract class MixinOmniOcularJSEngine {

    @Unique
    private static final ThreadLocal<OmniOcularTooltipCache.CacheKey> ezmodopt$pendingKey = new ThreadLocal<>();

    @Inject(method = "getBody", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ezmodopt$cacheOrGuardJsBody(
        Map<Pattern, Node> patternMap, NBTTagCompound nbt, String id, EntityPlayer player,
        CallbackInfoReturnable<List<String>> cir
    ) {
        ezmodopt$pendingKey.remove();
        if (JSEngine.engine == null) {
            cir.setReturnValue(Collections.emptyList());
            return;
        }
        if (!EzModOptConfig.enableTooltipJsCache || id == null || nbt == null || patternMap == null) {
            return;
        }
        OmniOcularTooltipCache.CacheKey key = new OmniOcularTooltipCache.CacheKey(patternMap, id, nbt, player);
        List<String> cached = OmniOcularTooltipCache.get(key);
        if (cached != null) {
            cir.setReturnValue(cached);
            return;
        }
        ezmodopt$pendingKey.set(key);
    }

    @Inject(method = "getBody", at = @At("RETURN"), require = 0)
    private static void ezmodopt$storeJsBody(
        Map<Pattern, Node> patternMap, NBTTagCompound nbt, String id, EntityPlayer player,
        CallbackInfoReturnable<List<String>> cir
    ) {
        OmniOcularTooltipCache.CacheKey key = ezmodopt$pendingKey.get();
        ezmodopt$pendingKey.remove();
        if (key == null || JSEngine.engine == null || !EzModOptConfig.enableTooltipJsCache) {
            return;
        }
        List<String> result = cir.getReturnValue();
        if (result != null && !result.isEmpty()) {
            OmniOcularTooltipCache.put(key, result);
        }
    }
}
