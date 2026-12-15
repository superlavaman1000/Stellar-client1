package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Commands.class)
abstract class CommandHook {
 @Inject(method="<init>",at=@At("RETURN"))
 private void dojo$register(CallbackInfo ci) {
  Arena.register(((Commands)(Object)this).getDispatcher());
 }
}
