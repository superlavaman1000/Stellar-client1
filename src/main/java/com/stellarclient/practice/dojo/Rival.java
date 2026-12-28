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

 private int delay,critAt;
 // ---- How a person fights (see think): what it has seen of you, its aim, keys and habits.
 /** Where it saw your eyes, newest last: it reacts to where you were a few ticks ago, like a person. */
 private final ArrayDeque<Vec3> seen=new ArrayDeque<>();
 /** Its aim wanders off your centre by this much (degrees), and its mouse has some speed. */
 private float aimYaw,aimPitch,yawSpeed;
 /** The strafe key it holds (-1 A, 0 none, 1 D), for how many more ticks, and the pattern (0 straight, 1 ADAD, 2 circle). */
 private int strafeKey,strafeLeft,pattern;
 /** Ticks left with W let go after a hit (W-tap), or holding S (S-tap). */
 private int wtap,stap;
 /** A sprint hit stops sprinting; like a person it has to let go of W before it can sprint again. */
 private boolean sprintLock;
 /** You just hit it (read by the next think), the tick it noticed, and the tick it will jump to reset that knockback (-1: it won't). */
 private boolean hurtNew;
 private int hurtAt=-100,jumpAt=-1;
 /** Ticks it stands there doing nothing (a beginner thinking), and its click: the charge it clicks at and how late it is. */
 private int pause,readyFor,late;
 private double clickAt=1;
 private boolean critRolled,critTry;
 /** Its playstyle for this round, 0 careful spacer to 1 rusher, and how much it likes to crit and strafe in circles. */
 private final double style,critLove,circles;
 /**
  * Adaptive skill, 1 to 10 (0: off, the fixed Easy / Medium / Hard levels are used). Easy is about 1.5, Medium 4.5,
  * Hard 8. See think for how it plays.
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
  if(hit&&ready)hurtNew=true;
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
  style=rng.nextDouble();critLove=.6+.8*rng.nextDouble();circles=rng.nextDouble();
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
    *///?} else if >=1.21.4 && !=1.21.6 {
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
 // The server moves the bot, so it counts its falls too: crits and mace smashes need them.
 //? if !=1.21.4 {
 //? if >=1.21.2
 @Override public boolean isClientAuthoritative(){return false;}
 //?} else
 //@Override public boolean isControlledByClient(){return false;}
 // Before 1.21.9 the game asks for the name while it is still building the player, before shown is set.
 @Override public net.minecraft.network.chat.Component getName(){return net.minecraft.network.chat.Component.literal(shown==null?NAME:shown);}
 @Override public net.minecraft.network.chat.Component getTabListDisplayName(){return net.minecraft.network.chat.Component.literal(shown);}
 @Override public void die(DamageSource damage){getInventory().clearContent();super.die(damage);}
 @Override public void tick(){
  if(impulse!=null){setDeltaMovement(impulse);impulse=null;}
  if(fixed!=null){setDeltaMovement(Vec3.ZERO);snapTo(fixed);setNoGravity(true);}
  super.tick();
  //? if <=1.21.2 {
  /*// Up to 1.21.3 a server player only falls through this, which the packets of a real one call.
  Vec3 from=position();
  if(isAlive()){doTick();if(isAlive())doCheckFallDamage(getX()-from.x,getY()-from.y,getZ()-from.z,onGround());}
  *///?} else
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
 /** Counts what it did (W-taps, jump resets, whiffs...) next to its kit tricks, for the game tests. */
 private void count(String what){if(kit!=null)kit.count(what);}
 /** A click at the air: the swing, and the attack charge starts over (how spam clicking costs a person damage). */
 private void whiff(){
  //? if >=26.3 {
  swingAndResetAttackStrength(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
  //?} else
  /*swing(InteractionHand.MAIN_HAND,true);resetAttackStrengthTicker();*/
 }
 /**
  * One tick of fighting. Level 0 is the drills' bot (stands, blocks, turns to you), 1 to 3 the fixed Easy, Medium
  * and Hard, and skill (1 to 10) the adaptive bot. Easy is about skill 2, Medium 5, Hard 8.
  *
  * <p>It plays like a person, with the habits good players have and the mistakes weaker ones make:
  * <ul>
  * <li>It reacts to where you were a few ticks ago (7 ticks at skill 1, 2 at skill 10); good bots lead you.</li>
  * <li>Its mouse turns smoothly, wanders a little off your centre and overshoots big flicks; weaker bots wander more.</li>
  * <li>Strafing comes in spells of random length: ADAD, long circle strafes, or straight in; it flips when you hit it
  * or it walks into a wall. Every round the bot gets a new playstyle (careful spacer or rusher, crits, circles).</li>
  * <li>A sprint hit stops sprinting, so it has to let go of W to sprint again: good bots W-tap or S-tap right after
  * each hit; weaker bots often forget and lose their sprint knockback.</li>
  * <li>When you hit it, good bots jump on time (a jump reset) to take less knockback.</li>
  * <li>Good bots space at the edge of reach while their swing charges, then step in; weaker bots crowd you.</li>
  * <li>Weaker bots also stop to think, click early (weak hits), swing at the air, and jump at bad times.</li>
  * </ul>
  * It never reaches further than a player can, swings faster than the attack charge allows or aims through walls.
  */
 void think(ServerPlayer target,int level,boolean shield,boolean ready){
  if(level==0||!ready||!target.isAlive()||target.isCreative()||target.isSpectator()){
   Vec3 delta=target.getEyePosition().subtract(getEyePosition());
   float aim=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
   float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
   float turn=skill>0?(float)(10+5.5*skill):level==3?48:level==2?26:14;
   if(tracking){setYRot(getYRot()+Mth.clamp(Mth.wrapDegrees(aim-getYRot()),-turn,turn));
   setXRot(getXRot()+Mth.clamp(pitch-getXRot(),-20,20));
   }else{setYRot(0);setXRot(0);}
   setYHeadRot(getYRot());setYBodyRot(getYRot());
   setJumping(false);seen.clear();hurtNew=false;
   if(practice&&shield&&ready&&level==0&&!isUsingItem()&&getOffhandItem().is(Items.SHIELD)&&!getCooldowns().isOnCooldown(getOffhandItem()))startUsingItem(InteractionHand.OFF_HAND);
   move(0,0,false);return;
  }
  final double e=skill>0?skill:level==1?2:level==2?5:8;
  final double weak=(10-e)/9; // 1 at skill 1, 0 at skill 10: how much it messes up

  // ---- What it sees: you, a reaction time ago. Good bots lead where you are heading.
  seen.addLast(target.getEyePosition());
  int react=(int)Math.round(Mth.clamp(7.2-.52*e,2,7));
  while(seen.size()>react+2)seen.removeFirst();
  var it=seen.descendingIterator();
  Vec3 newest=it.next(),view=newest,before=newest;
  for(int i=0;i<react&&it.hasNext();i++){before=view;view=it.next();}
  Vec3 heading=before.subtract(view);
  Vec3 goal=view.add(heading.scale(react*Math.min(1,e/9.0)));

  Vec3 delta=goal.subtract(getEyePosition());
  double range=target.getEyePosition().subtract(getEyePosition()).horizontalDistance();
  double seenRange=delta.horizontalDistance();

  // ---- The mouse: a smooth turn toward you, wandering off centre, overshooting big flicks.
  aimYaw=aimYaw*.92f+(float)(rng.nextGaussian()*1.5*weak);
  aimPitch=aimPitch*.9f+(float)(rng.nextGaussian()*.8*weak);
  float aim=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z))+aimYaw;
  float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,seenRange))+aimPitch;
  float error=Mth.wrapDegrees(aim-getYRot());
  float gain=(float)(.32+.065*e);
  if(Math.abs(error)>30&&rng.nextDouble()<.5*weak)gain*=1.3f; // overshoot
  float want=Mth.clamp(error*gain,-(float)(10+5.5*e),(float)(10+5.5*e));
  yawSpeed+=(want-yawSpeed)*(float)(.55+.045*e);
  yawSpeed+=(float)(rng.nextGaussian()*.35*weak);
  if(tracking){setYRot(getYRot()+yawSpeed);
  setXRot(Mth.clamp(getXRot()+Mth.clamp((pitch-getXRot())*gain,-20,20),-90,90));
  }else{setYRot(0);setXRot(0);}
  setYHeadRot(getYRot());setYBodyRot(getYRot());
  setJumping(false);

  float trueAim=(float)Math.toDegrees(Math.atan2(-(target.getX()-getX()),target.getZ()-getZ()));
  float off=Math.abs(Mth.wrapDegrees(trueAim-getYRot()));
  // On target: your hitbox (0.3 each side, a little more for the swing) as seen from where it stands.
  boolean lined=!tracking||off<Math.toDegrees(Math.atan2(.55,Math.max(.6,range)));
  //? if !=1.21.4 {
  //? if <1.21.2 {
  /*boolean close=target.getBoundingBox().distanceToSqr(getEyePosition())<=9.0;
  *///?} else if =1.21.5 || =1.21.6 {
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
  if(kit!=null)kit.act(target,range,close,e);
  boolean busy=kit!=null&&kit.busy;
  float charge=getAttackStrengthScale(.5f);

  boolean block=!busy&&shield && getOffhandItem().is(Items.SHIELD) && range<4.1 && charge<.6f && (kit==null&&practice||e>=3) && !getCooldowns().isOnCooldown(getOffhandItem());
  if(block&&!isUsingItem())startUsingItem(InteractionHand.OFF_HAND);
  if(!block&&!busy&&isUsingItem()&&getUsedItemHand()==InteractionHand.OFF_HAND&&getOffhandItem().is(Items.SHIELD))stopUsingItem();

  // ---- You hit it: flip the strafe (most players do), and maybe jump to reset the knockback.
  if(hurtNew){
   hurtNew=false;hurtAt=tickCount;
   if(rng.nextDouble()<.35+.05*e){strafeKey=strafeKey==0?(rng.nextBoolean()?1:-1):-strafeKey;strafeLeft=4+rng.nextInt(8);count("switch");}
   jumpAt=-1;
   if(e>=2.5&&rng.nextDouble()<Math.min(.9,.06+.085*e))
    jumpAt=tickCount+(e>=8?0:e>=5?rng.nextInt(2):rng.nextInt(3));
  }
  boolean jumpReset=jumpAt>=0&&tickCount>=jumpAt&&onGround()&&!busy;
  if(jumpReset){setJumping(true);jumpAt=-1;if(tickCount-hurtAt<=2)count("jumpreset");}
  else if(jumpAt>=0&&tickCount>jumpAt+3)jumpAt=-1;

  // ---- Strafing: spells of random length, picked by skill and playstyle.
  if(--strafeLeft<=0||horizontalCollision&&strafeKey!=0){
   double r=rng.nextDouble();
   if(e<2.5&&r<.7||r<.12*weak+.04){pattern=0;strafeKey=0;strafeLeft=8+rng.nextInt(e<3?30:14);}
   else if(r<.5+.25*(1-circles)){pattern=1;strafeKey=strafeKey==0?(rng.nextBoolean()?1:-1):-strafeKey;strafeLeft=2+rng.nextInt(e>=6?5:8);}
   else{pattern=2;strafeKey=rng.nextDouble()<.7&&strafeKey!=0?-strafeKey:(rng.nextBoolean()?1:-1);strafeLeft=10+rng.nextInt(20);}
   if(e<5&&rng.nextDouble()<.25*weak)strafeLeft+=10; // keeps doing the same thing too long
  }
  if(range>7)strafeKey=pattern==2&&e>=5?strafeKey:0;

  // ---- A beginner stops to think now and then; that's when you get free hits.
  if(pause>0){pause--;move(0,0,false);return;}
  if(!busy&&e<5&&rng.nextDouble()<.006*(5-e)){pause=5+rng.nextInt(12);count("hesitate");}

  // ---- Its click: it waits for its swing to charge (weaker bots click early or late), then swings when it's on you.
  if(charge>=clickAt)readyFor++;
  boolean swingReady=charge>=clickAt&&readyFor>late;
  if(!critRolled&&charge>.55f){critRolled=true;critTry=e>=3&&rng.nextDouble()<Math.min(.9,(.07*e-.1)*critLove);}

  // ---- Feet: close in when its swing is (nearly) ready, hold the edge of reach while it charges.
  float forward;
  double edge=3.1+.4*(1-style);
  if(range>edge+.6||swingReady||charge>.8f)forward=1;
  else if(e<4)forward=range>1.6?1:0;          // crowds you
  else if(range<2.3-.6*style)forward=-1;      // too close: back off a step
  else forward=style>.6?.5f:0;
  if(wtap>0){wtap--;forward=0;}
  if(stap>0){stap--;forward=-1;}
  if(busy&&kit.back)forward=-.9f;
  if(!lined&&off>60)forward=.05f;             // turning round first
  if(jumpReset)forward=1;
  float strafe=strafeKey*(e<2.5?.6f:1f);
  if(block){forward*=.25f;strafe*=.25f;}
  if(e<3)forward*=.85f;

  // A crit: a jump when it's close and about ready, the hit on the way down (no sprint in the air, so no sprint knockback).
  if(critTry&&onGround()&&range>2.2&&range<4.3&&charge>.72f&&!crit&&!block&&!busy){crit=true;critAt=tickCount;setJumping(true);}
  if(crit&&(range>5||tickCount-critAt>14))crit=false; // landed without the hit
  // A beginner jumps at the wrong time; a good one sprint-jumps to close a long gap.
  if(!crit&&onGround()&&!busy){
   if(e<4&&rng.nextDouble()<.012*weak)setJumping(true);
   else if(e>=4&&range>6&&range<14&&lined&&rng.nextDouble()<.05){setJumping(true);count("hop");}
  }
  if(horizontalCollision&&range>3&&onGround())setJumping(true);

  if(forward<=.5f)sprintLock=false;
  boolean sprint=!sprintLock&&forward>.6f&&!crit&&!block&&(e>=2||rng.nextDouble()<.5);
  if(!tracking){
   double angle=Math.toRadians(trueAim-getYRot());
   float f=(float)(Math.cos(angle)*forward+Math.sin(angle)*strafe);
   strafe=(float)(Math.cos(angle)*strafe-Math.sin(angle)*forward);forward=f;
  }
  move(forward,strafe,sprint);

  if(block||busy||delay>0){if(delay>0)delay--;return;}
  boolean falling=!crit||getDeltaMovement().y<0&&!onGround()||onGround()&&!jumping&&e<5&&rng.nextDouble()<.5;
  if(swingReady&&lined&&close&&falling&&hasLineOfSight(target)){
   boolean wasSprinting=isSprinting();
   boolean critHit=crit&&!onGround()&&getDeltaMovement().y<0;
   boolean axeOnShield=kit!=null&&target.isBlocking()&&BotKit.axe(getMainHandItem());
   attack(target);
   if(axeOnShield&&!target.isBlocking())count("axe"); // the axe knocked the shield down
   //? if >=26.3 {
   swingAndResetAttackStrength(InteractionHand.MAIN_HAND,SwingAnimation.DEFAULT,true);
   //?} else
   /*swing(InteractionHand.MAIN_HAND,true);resetAttackStrengthTicker();*/
   count("hit");if(critHit)count("crit");
   crit=false;critRolled=false;readyFor=0;
   delay=1;
   // The next click: good bots click right on full charge, weaker ones early (a weak hit) or late.
   clickAt=e>=7?.94+.06*rng.nextDouble():Math.max(.5,1-rng.nextDouble()*.5*weak*weak*1.3);
   late=(int)Math.max(0,Math.round(rng.nextGaussian()*(.5+1.6*weak)+5.5*weak));
   // A sprint hit ends the sprint. Good bots let go of W at once (W-tap), careful ones step back (S-tap).
   if(wasSprinting){
    sprintLock=true;
    if(e>=2.5&&rng.nextDouble()<Math.min(.95,.2+.08*e)){
     if(style<.4&&e>=5&&rng.nextDouble()<.6){stap=1+rng.nextInt(e>=8?2:3);count("stap");}
     else{wtap=1+rng.nextInt(e>=7?2:3);count("wtap");}
    }
   }
  }else if(!busy&&!lined&&range<4.5&&charge>.3f&&rng.nextDouble()<.06*weak*weak){
   whiff();readyFor=0;count("whiff");
  }
 }
}

