package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(MinecraftServer.class)
abstract class ServerHook {
 @Unique private Arena dojo$session;
 @Inject(method="tickChildren",at=@At("TAIL"))
 private void dojo$tick(CallbackInfo ci) {
  MinecraftServer s=(MinecraftServer)(Object)this;
  com.stellarclient.practice.hub.HubBuilder.serverTick(s);
  if(dojo$session==null) dojo$session=new Arena(s);
  dojo$session.tick();
 }
}
