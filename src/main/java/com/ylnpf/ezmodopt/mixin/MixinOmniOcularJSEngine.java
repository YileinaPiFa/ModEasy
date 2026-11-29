package com.ylnpf.ezmodopt.mixin;

import com.ylnpf.ezmodopt.EzModOptConfig;
import com.ylnpf.ezmodopt.memory.OmniOcularTooltipCache;
import me.exz.omniocular.waila.JSEngine;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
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

    @Inject(method = "getBody", at = @At("HEAD"), cancellable = true, require = 0)
    private static void ezmodopt$cacheOrGuardJsBody(
        Map<Pattern, Node> patternMap, NBTTagCompound nbt, String id, EntityPlayer player,
        CallbackInfoReturnable<List<String>> cir
    ) {
        if (JSEngine.engine == null) {
            cir.setReturnValue(Collections.emptyList());
            return;
        }
        if (!EzModOptConfig.enableTooltipJsCache || id == null || nbt == null) {
            return;
        }
        String key = id + "#" + nbt.hashCode();
        List<String> cached = OmniOcularTooltipCache.get(key);
        if (cached != null) {
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "getBody", at = @At("RETURN"), require = 0)
    private static void ezmodopt$storeJsBody(
        Map<Pattern, Node> patternMap, NBTTagCompound nbt, String id, EntityPlayer player,
        CallbackInfoReturnable<List<String>> cir
    ) {
        if (!EzModOptConfig.enableTooltipJsCache || id == null || nbt == null) {
            return;
        }
        List<String> result = cir.getReturnValue();
        if (result != null) {
            OmniOcularTooltipCache.put(id + "#" + nbt.hashCode(), result);
        }
    }
}
