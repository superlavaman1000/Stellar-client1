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
 /**
  * In the practice hub (Training: the arenas, duels and drills) the bot is the trainer. A profile name can't be
  * longer than 16 characters, so it is KremyryTrainer underneath; KremyryTheTrainer is what you see (its name tag
  * through BotLook, the tab list, chat and death messages).
  */
 static final String TRAINER="KremyryTrainer",TRAINER_NAME="KremyryTheTrainer";
 /** The name shown for this bot. */
 final String shown;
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
 /**
  * Adaptive skill, 1 to 10 (0: off, the fixed Easy / Medium / Hard levels are used). Easy is about 1.5, Medium 4.5,
  * Hard 8; past that it turns faster, strafes harder and crits every exchange. It never reaches further than a
  * player can, clicks faster than the attack cooldown allows or aims through walls.
  */
 double skill;
 /** Skill of the adaptive bot, for the duel bar and tests. */
 public static String skillName(double s){return "Adaptive "+(int)Math.round(s);}
 boolean ready;
 /** The MCTiers kit the bot fights with (Training spawns it with yours), or null for the sword-and-shield bot. */
 BotKit kit;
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

 Rival(ServerLevel w,Vec3 pos,float heading){this(w,pos,heading,false);}
 Rival(ServerLevel w,Vec3 pos,float heading,boolean trainer) {
  super(w.getServer(),w,new GameProfile(ID,trainer?TRAINER:NAME),ClientInformation.createDefault());
  shown=trainer?TRAINER_NAME:NAME;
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
 @Override public net.minecraft.network.chat.Component getName(){return net.minecraft.network.chat.Component.literal(shown);}
 @Override public net.minecraft.network.chat.Component getTabListDisplayName(){return net.minecraft.network.chat.Component.literal(shown);}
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
 /** An attack the way a player makes one: the hit, the swing, the cooldown reset. */
 void strike(net.minecraft.world.entity.Entity e){
  attack(e);
  //? if >=26.3 {
  swingAndResetAttackStrength(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
  //?} else
  /*swing(InteractionHand.MAIN_HAND,true);resetAttackStrengthTicker();*/
 }
 /** The arm swing alone (placing a block or a crystal). */
 void swingOnly(){
  //? if >=26.3 {
  swing(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
  //?} else
  /*swing(InteractionHand.MAIN_HAND,true);*/
 }
 void think(ServerPlayer target,int level,boolean shield,boolean ready){
  Vec3 delta=target.getEyePosition().subtract(getEyePosition());
  double range=delta.horizontalDistance();
  float aim=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
  float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,range));
  double s=skill;
  float turn=s>0?(float)(10+5.5*s):level==3?48:level==2?26:14;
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
  // With a kit, its tricks come first (healing, combos, crystals, a shot from range); they skip the melee below.
  if(kit!=null)kit.act(target,range,close,s>0?s:level==1?2:level==2?5:8);
  boolean busy=kit!=null&&kit.busy;
  boolean block=!busy&&shield && getOffhandItem().is(Items.SHIELD) && range<4.1 && delay>5 && (kit==null&&practice||(s>0?s>=3:level>=2)) && !getCooldowns().isOnCooldown(getOffhandItem());
  if(block&&!isUsingItem())startUsingItem(InteractionHand.OFF_HAND);
  if(!block&&!busy&&isUsingItem()&&getUsedItemHand()==InteractionHand.OFF_HAND&&getOffhandItem().is(Items.SHIELD))stopUsingItem();
  boolean crits=s>0?s>=6&&(s>=9||combo%(s>=7.5?2:3)==1):level==3&&combo%3==1;
  if(crits&&onGround()&&range>2.3&&range<4.45&&delay<=6&&!crit){
   crit=true;setJumping(true);
  }
  if(horizontalCollision&&range>3&&onGround())setJumping(true);
  if(range>5||delay>6)crit=false;
  float strafe=s>0?(s<2?0:side*(range>5?0.16f:(float)Math.min(.85,.09*s))):level==1?0:side*(range>5?0.16f:level==2?0.48f:0.72f);
  float forward=range>2.7?1:range<1.75?-.7f:.22f;
  if(retreat>0&&range<3.0)forward=-.85f;
  if(busy&&kit.back)forward=-.9f;
  if(!lined)forward=.05f;
  if(block){forward*=.25f;strafe*=.25f;}
  if(s>0?s<3:level==1)forward*=.78f;
  if(!tracking){
   double angle=Math.toRadians(aim-getYRot());
   float f=(float)(Math.cos(angle)*forward+Math.sin(angle)*strafe);
   strafe=(float)(Math.cos(angle)*strafe-Math.sin(angle)*forward);forward=f;
  }
  move(forward,strafe,(s>0?s>=2.5:level>1)&&forward>.6f&&!crit&&!block);
  if(!block&&!busy&&lined&&close&&delay==0&&getAttackStrengthScale(.5f)>.97f&&hasLineOfSight(target)
     &&(!crit||getDeltaMovement().y<0||onGround()&&!jumping)){
   attack(target);
   //? if >=26.3 {
   swingAndResetAttackStrength(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
   //?} else
   /*swing(InteractionHand.MAIN_HAND,true);resetAttackStrengthTicker();*/
   combo++;crit=false;
   delay=(int)Math.ceil(getCurrentItemAttackStrengthDelay())+(s>0?(int)Math.max(0,Math.round(13-1.6*s)):level==1?12:level==2?3:0);
   retreat=s>0?(s>=7?4:s>=4?2:0):level==3?4:level==2?2:0;
  }
 }
}

