package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Commands.class)
abstract class CommandHook {
 //? if >=26.4 {
 /*// 26.4 builds the dispatcher inside the constructor and keeps only parsed trees, so add ours while it is built.
 @Redirect(method="<init>",at=@At(value="INVOKE",target="Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
 @SuppressWarnings("unchecked")
 private void dojo$register(java.util.function.Consumer<Object> registration, Object dispatcher) {
  registration.accept(dispatcher);
  Arena.register((com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>) dispatcher);
 }
 *///?} else {
 @Inject(method="<init>",at=@At("RETURN"))
 private void dojo$register(CallbackInfo ci) {
  Arena.register(((Commands)(Object)this).getDispatcher());
 }
 //?}
}
