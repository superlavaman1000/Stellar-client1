package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
//? if =1.21.2 || >=1.21.11
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;

public final class Rival extends ServerPlayer {
 static final String NAME="FixzyTheBot";
 private static final UUID ID=UUID.fromString("ce83e929-2c0a-3d26-88bf-537e72f289dc");
 private Vec3 impulse;
 boolean tracking=true,infinite,practice;
 Vec3 fixed;
 private ItemStack savedOffhand;
 public void prepareTotem(){
  if(!infinite)return;
  var off=getOffhandItem();
  if(!off.isEmpty()&&!off.is(Items.TOTEM_OF_UNDYING))savedOffhand=off;
  if(!off.is(Items.TOTEM_OF_UNDYING))setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));
 }
 public void restoreOffhand(){
  if(!infinite)return;
  if(savedOffhand!=null){setItemSlot(EquipmentSlot.OFFHAND,savedOffhand);savedOffhand=null;}
  else if(getOffhandItem().isEmpty())setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));
 }

 private int delay, change, side=1, combo, retreat;
 boolean ready;
 private boolean crit;
 //? if =1.21.5
 /*@Override public boolean hasClientLoaded(){return true;}*/
 //? if <1.21.2 {
 /*@Override public boolean hurt(DamageSource source,float damage){
 *///?} else
 @Override public boolean hurtServer(ServerLevel w,DamageSource source,float damage){
  float before=getHealth();boolean shield=isBlocking();
  //? if <1.21.2 {
  /*boolean hit=ready && super.hurt(source,damage);
  *///?} else
  boolean hit=ready && super.hurtServer(w,source,damage);
  if(ready&&watcher!=null)watcher.hurt(source,before-getHealth(),shield);
  return hit;
 }
 /** A practice drill listening to this bot's hits: what hit it, the health it lost, and whether its shield was up. */
 interface Watcher{void hurt(DamageSource source,float dealt,boolean shield);}
 Watcher watcher;
 private final Random rng=new Random();

 Rival(ServerLevel w,Vec3 pos,float heading) {
  super(w.getServer(),w,new GameProfile(ID,NAME),ClientInformation.createDefault());
  connection=new ServerGamePacketListenerImpl(w.getServer(),new net.minecraft.network.Connection(PacketFlow.SERVERBOUND),this,
      CommonListenerCookie.createInitial(getGameProfile(),false)){
   // A local opponent has no socket. Reapply melee velocity the same way a client would.
   @Override public void send(Packet<?> packet){
    //? if !=1.21.4 {
    //? if >=26.1 || =1.21.2 {
    if(packet instanceof ClientboundSetEntityMotionPacket motion && motion.id()==Rival.this.getId())
     impulse=motion.movement();
    //?} else if =1.21.5 {
    /*if(packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId()==Rival.this.getId())
     impulse=new Vec3(motion.getXa(),motion.getYa(),motion.getZa());
    *///?} else if >=1.21.4 {
    /*if(packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId()==Rival.this.getId())
     impulse=motion.getMovement();
    *///?} else {
    /*if(packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId()==Rival.this.getId())
     impulse=new Vec3(motion.getXa(),motion.getYa(),motion.getZa());
    *///?}
    //?} else {
    /*if(packet instanceof ClientboundSetEntityMotionPacket motion && motion.getId()==Rival.this.getId())
     impulse=new Vec3(motion.getXa(),motion.getYa(),motion.getZa());
    *///?}
   }
   //? if !=1.21.4 {
   //? if <1.21.2 {
   /*@Override public void send(Packet<?> packet,PacketSendListener listener){send(packet);}
   *///?} else if =1.21.5 {
   /*@Override public void send(Packet<?> packet,net.minecraft.network.PacketSendListener listener){send(packet);}
   *///?} else {
   @Override public void send(Packet<?> packet,io.netty.channel.ChannelFutureListener listener){send(packet);}
   // 1.21.9 and 1.21.10 keep "loaded" on the player instead (setClientLoaded below).
   //? if =1.21.2 || >=1.21.11
   @Override public boolean hasClientLoaded(){return true;}
   //?}
   //?} else {
   /*@Override public void send(Packet<?> packet,net.minecraft.network.PacketSendListener listener){send(packet);}
   *///?}
  };
  //? if >=1.21.4 <1.21.11 && !=1.21.5 {
  /*setClientLoaded(true);
  *///?}
  snapTo(pos,heading,0);
  setYHeadRot(heading);
  setYBodyRot(heading);
  setGameMode(GameType.ADVENTURE);
  getAbilities().invulnerable=false;
  getAbilities().flying=false;
  setOnGround(true);
  if(!OrbitAddons.LOOK)wearOwnerLayers(w);
 }
 // The bot wears your skin on your screen (BotLook); match the skin layers (hat, jacket, sleeves) you show.
 private void wearOwnerLayers(ServerLevel w){
  for(var owner:w.getServer().getPlayerList().getPlayers()){
   if(owner instanceof Rival)continue;
   var base=ClientInformation.createDefault();
   updateOptions(new ClientInformation(base.language(),base.viewDistance(),base.chatVisibility(),base.chatColors(),owner.clientInformation().modelCustomisation(),
     //? if <1.21.2 {
     /*base.mainHand(),base.textFilteringEnabled(),base.allowsListing()));
     *///?} else
     base.mainHand(),base.textFilteringEnabled(),base.allowsListing(),base.particleStatus()));
   return;
  }
 }
 //? if !=1.21.4 {
 //? if >=1.21.2
 @Override public boolean isClientAuthoritative(){return false;}
 //?}
 @Override public void die(DamageSource damage){getInventory().clearContent();super.die(damage);}
 @Override public void tick(){
  if(impulse!=null){setDeltaMovement(impulse);impulse=null;}
  if(fixed!=null){setDeltaMovement(Vec3.ZERO);snapTo(fixed);setNoGravity(true);}
  super.tick();
  if(isAlive())doTick();
  if(fixed!=null){setDeltaMovement(Vec3.ZERO);snapTo(fixed);}
 }
 private void move(float forward,float lateral,boolean sprint){
  float norm=(float)Math.max(1,Math.hypot(forward,lateral));
  zza=forward/norm;xxa=lateral/norm;setSprinting(sprint);
 }
 void think(ServerPlayer target,int level,boolean shield,boolean ready){
  Vec3 delta=target.getEyePosition().subtract(getEyePosition());
  double range=delta.horizontalDistance();
  float aim=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
  float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,range));
  float turn=level==3?48:level==2?26:14;
  if(tracking){setYRot(getYRot()+Mth.clamp(Mth.wrapDegrees(aim-getYRot()),-turn,turn));
  setXRot(getXRot()+Mth.clamp(pitch-getXRot(),-20,20));
  }else{setYRot(0);setXRot(0);}
  setYHeadRot(getYRot());setYBodyRot(getYRot());
  setJumping(false);
  if(!ready||level==0||!target.isAlive()||target.isCreative()||target.isSpectator()){
   if(practice&&shield&&ready&&level==0&&!isUsingItem()&&getOffhandItem().is(Items.SHIELD)&&!getCooldowns().isOnCooldown(getOffhandItem()))startUsingItem(InteractionHand.OFF_HAND);
   move(0,0,false);return;
  }

  if(--change<=0||horizontalCollision){side=-side;change=9+rng.nextInt(13);}
  if(delay>0)delay--;
  if(retreat>0)retreat--;
  boolean lined=!tracking||Math.abs(Mth.wrapDegrees(aim-getYRot()))<24;
  //? if !=1.21.4 {
  //? if <1.21.2 {
  /*boolean close=target.getBoundingBox().distanceToSqr(getEyePosition())<=9.0;
  *///?} else if =1.21.5 {
  /*boolean close=canInteractWithEntity(target.getBoundingBox(),0.0);
  *///?} else if >=26.1 || =1.21.2 {
  boolean close=isWithinAttackRange(getMainHandItem(),target.getBoundingBox(),0.0);
  //?} else if >=1.21.11 {
  /*boolean close=isWithinAttackRange(target.getBoundingBox(),0.0);
  *///?} else
  /*boolean close=canInteractWithEntity(target.getBoundingBox(),0.0);*/
  //?} else {
  /*boolean close=isWithinAttackRange(getMainHandItem(),target.getBoundingBox(),0.0);
  *///?}
  boolean block=shield && getOffhandItem().is(Items.SHIELD) && range<4.1 && delay>5 && (practice||level>=2) && !getCooldowns().isOnCooldown(getOffhandItem());
  if(block&&!isUsingItem())startUsingItem(InteractionHand.OFF_HAND);
  if(!block&&isUsingItem())stopUsingItem();
  if(level==3&&onGround()&&range>2.3&&range<4.45&&delay<=6&&combo%3==1&&!crit){
   crit=true;setJumping(true);
  }
  if(horizontalCollision&&range>3&&onGround())setJumping(true);
  if(range>5||delay>6)crit=false;
  float strafe=level==1?0:side*(range>5?0.16f:level==2?0.48f:0.72f);
  float forward=range>2.7?1:range<1.75?-.7f:.22f;
  if(retreat>0&&range<3.0)forward=-.85f;
  if(!lined)forward=.05f;
  if(block){forward*=.25f;strafe*=.25f;}
  if(level==1)forward*=.78f;
  if(!tracking){
   double angle=Math.toRadians(aim-getYRot());
   float f=(float)(Math.cos(angle)*forward+Math.sin(angle)*strafe);
   strafe=(float)(Math.cos(angle)*strafe-Math.sin(angle)*forward);forward=f;
  }
  move(forward,strafe,level>1&&forward>.6f&&!crit&&!block);
  if(!block&&lined&&close&&delay==0&&getAttackStrengthScale(.5f)>.97f&&hasLineOfSight(target)
     &&(!crit||getDeltaMovement().y<0||onGround()&&!jumping)){
   attack(target);
   //? if >=26.3 {
   swingAndResetAttackStrength(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
   //?} else
   /*swing(InteractionHand.MAIN_HAND,true);resetAttackStrengthTicker();*/
   combo++;crit=false;
   delay=(int)Math.ceil(getCurrentItemAttackStrengthDelay())+(level==1?12:level==2?3:0);
   retreat=level==3?4:level==2?2:0;
  }
 }
}

