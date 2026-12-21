package com.stellarclient.practice.dojo;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.core.component.DataComponents;

/**
 * How the trainer (KremyryTheTrainer) fights with an MCTiers kit (Loadout 1-8): it carries the whole kit and uses it like a player of
 * that mode. Pot and NethPot throw Healing II at their feet; UHC, SMP, NethPot, Crystal and Mace eat golden apples;
 * Mace jumps with a wind charge and smashes on the way down (axe first if your shield is up); an axe breaks your
 * shield; pearls close distance; UHC and Axe shoot from range; Crystal places obsidian and crystals next to you;
 * a popped totem is replaced from the inventory. How well and how fast all of it happens follows the bot's skill
 * (1-10): a low skill heals late, misses combos and reacts slowly.
 */
final class BotKit {
 /** The MCTiers duel formats: first to this many round wins, by kit (index 1-8). */
 static final int[] FT={0,3,10,6,10,4,3,10,3};
 static final String[] MODES={"","crystal","sword","uhc","pot","nethpot","smp","axe","mace"};
 static int mode(String name){for(int i=1;i<MODES.length;i++)if(MODES[i].equals(name))return i;return 0;}

 final Rival bot;
 final int kit;
 /** What the bot did, for the game tests and the round summary. */
 final Map<String,Integer> used=new TreeMap<>();
 /** Set by act(): no melee this tick (eating, drawing, a crystal step), and whether to back away meanwhile. */
 boolean busy,back;
 private int wait,eat,draw,combo,air,totem,crystalStep,shieldSeen,buffWait=20;
 private BlockPos crystalAt;
 private final Random rng=new Random();
 BotKit(Rival bot,int kit){this.bot=bot;this.kit=kit;}

 void count(String what){used.merge(what,1,Integer::sum);}
 String usedText(){var b=new StringBuilder();used.forEach((k,v)->b.append(k).append('=').append(v).append(' '));return b.toString().trim();}

 // ------------------------------------------------------------------ inventory

 int find(Predicate<ItemStack> what,boolean hotbarOnly){
  var inv=bot.getInventory();
  for(int i=0;i<(hotbarOnly?9:36);i++)if(what.test(inv.getItem(i)))return i;
  return -1;
 }
 /** Selects a slot like a player: the hotbar directly, a stack from the rows into an empty hotbar slot. */
 boolean hold(int slot){
  if(slot<0)return false;
  var inv=bot.getInventory();
  if(slot>8){
   int to=find(ItemStack::isEmpty,true);
   if(to<0)return false;
   inv.setItem(to,inv.getItem(slot));inv.setItem(slot,ItemStack.EMPTY);slot=to;
  }
  inv.setSelectedSlot(slot);
  return true;
 }
 static boolean sword(ItemStack s){return s.is(Items.NETHERITE_SWORD)||s.is(Items.DIAMOND_SWORD)||s.is(Items.IRON_SWORD)||s.is(Items.STONE_SWORD);}
 static boolean axe(ItemStack s){return s.is(Items.NETHERITE_AXE)||s.is(Items.DIAMOND_AXE)||s.is(Items.IRON_AXE);}
 static boolean heal(ItemStack s){
  if(!s.is(Items.SPLASH_POTION))return false;
  var c=s.get(DataComponents.POTION_CONTENTS);
  return c!=null&&(c.is(Potions.HEALING)||c.is(Potions.STRONG_HEALING));
 }
 /** A splash potion with a lasting effect the bot doesn't have yet (Strength, Speed, Fire Resistance). */
 boolean buff(ItemStack s){
  if(!s.is(Items.SPLASH_POTION)||heal(s))return false;
  var c=s.get(DataComponents.POTION_CONTENTS);
  if(c==null)return false;
  for(MobEffectInstance e:c.getAllEffects())if(e.getEffect().value().isBeneficial()&&e.getDuration()>1&&!bot.hasEffect(e.getEffect()))return true;
  return false;
 }
 /** The weapon the bot fights with between tricks: the axe in Axe, otherwise its best sword. */
 void weapon(){
  int slot=kit==7?find(BotKit::axe,true):-1;
  if(slot<0)slot=find(BotKit::sword,true);
  if(slot<0)slot=find(BotKit::axe,true);
  if(slot>=0)hold(slot);
 }
 private void use(InteractionHand hand){
  var s=bot.getItemInHand(hand);
  s.use(bot.level(),bot,hand);
 }
 private void look(Vec3 at){
  var d=at.subtract(bot.getEyePosition());
  bot.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
  bot.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
  bot.setYHeadRot(bot.getYRot());
 }
 /** The pitch that lands a projectile (speed v, gravity g a tick) on a point dx away and dy higher; drag ignored. */
 static float lob(double dx,double dy,double v,double g){
  double v2=v*v,root=v2*v2-g*(g*dx*dx+2*dy*v2);
  if(root<0)return -45;
  return (float)-Math.toDegrees(Math.atan((v2-Math.sqrt(root))/(g*dx)));
 }

 // ------------------------------------------------------------------ the tick

 /** Called from Rival.think before its melee. s is the skill, 1-10. */
 /** For the game tests: how many ticks act() ran, and the last range it saw. */
 int acts;double lastRange;
 void act(ServerPlayer target,double range,boolean close,double s){
  busy=false;back=false;acts++;lastRange=range;
  if(wait>0)wait--;
  if(shieldSeen>0||target.isBlocking())shieldSeen++;
  if(!target.isBlocking())shieldSeen=0;
  bot.getFoodData().setFoodLevel(20);
  autoTotem(s);
  if(eat>0){eating(range);return;}
  if(draw>0){drawing(target,range,s);return;}
  if(air>0){flying(target,range,close,s);return;}
  if(crystalAt!=null){crystalStep(target,s);return;}
  if(wait>0){weapon();return;}
  float hp=bot.getHealth()+bot.getAbsorptionAmount();
  // Heal: Pot and NethPot splash; the rest eat. A low skill waits too long, a high one tops up early.
  if(hp<=6+s*.9&&potHeal(s))return;
  if(bot.getAbsorptionAmount()<=0&&hp<=7+s*.8&&gapple(range,s))return;
  if(buffWait>0)buffWait--;
  else if(range>4.5&&buffUp())return;
  if(kit==8&&maceCombo(target,range,s))return;
  if(close&&target.isBlocking()&&shieldBreak(target,s))return;
  if(kit==1&&crystal(target,range,s))return;
  if(range>12&&pearl(target,range,s))return;
  if(range>8&&range<32&&bot.hasLineOfSight(target)&&shoot(target,s))return;
  weapon();
 }

 private void autoTotem(double s){
  if(!bot.getOffhandItem().isEmpty()){totem=0;return;}
  int slot=find(st->st.is(Items.TOTEM_OF_UNDYING),false);
  if(slot<0)return;
  // A good player has the next totem in their hand within a few ticks.
  if(++totem<(int)Math.max(2,16-1.5*s))return;
  var inv=bot.getInventory();
  bot.setItemSlot(EquipmentSlot.OFFHAND,inv.getItem(slot));inv.setItem(slot,ItemStack.EMPTY);
  totem=0;count("totem");
 }
 private boolean potHeal(double s){
  if(kit!=4&&kit!=5)return false;
  int slot=find(BotKit::heal,false);
  if(slot<0||!hold(slot))return false;
  // At its feet when skilled; a beginner throws while still facing you and wastes some.
  bot.setXRot(s>=4?90:(float)(55+rng.nextInt(30)));
  use(InteractionHand.MAIN_HAND);count("pot");
  wait=(int)Math.max(3,13-s);back=true;busy=true;
  return true;
 }
 private boolean gapple(double range,double s){
  if(kit!=1&&kit!=3&&kit!=5&&kit!=6&&kit!=8)return false;
  if(range<2.5&&s>=5)return false; // a good player backs off first
  InteractionHand hand;
  if(bot.getOffhandItem().is(Items.GOLDEN_APPLE))hand=InteractionHand.OFF_HAND;
  else{int slot=find(st->st.is(Items.GOLDEN_APPLE),false);if(!hold(slot))return false;hand=InteractionHand.MAIN_HAND;}
  bot.stopUsingItem();use(hand);
  if(!bot.isUsingItem())return false;
  eat=40;count("gapple");busy=true;back=true;
  return true;
 }
 private void eating(double range){
  eat--;busy=true;back=range<6;
  if(!bot.isUsingItem()||eat==0){eat=0;bot.stopUsingItem();weapon();wait=2;}
 }
 private boolean buffUp(){
  int slot=find(this::buff,false);
  if(slot<0){buffWait=100;return false;}
  if(!hold(slot))return false;
  bot.setXRot(90);use(InteractionHand.MAIN_HAND);count("buff");
  wait=4;buffWait=20;busy=true;
  return true;
 }
 /** Axe on a raised shield. A beginner keeps hitting the shield for a while before it reacts. */
 private boolean shieldBreak(ServerPlayer target,double s){
  if(shieldSeen<(int)Math.max(1,11-s))return false;
  int slot=find(BotKit::axe,true);
  if(slot<0||!hold(slot))return false;
  bot.strike(target);count("axe");wait=2;busy=true;
  return true;
 }
 private void swing(){bot.swingOnly();}
 private boolean pearl(ServerPlayer target,double range,double s){
  if(s<3||kit!=1&&kit!=6&&kit!=8)return false;
  var pearl=find(st->st.is(Items.ENDER_PEARL),true);
  if(pearl<0)return false;
  var stack=bot.getInventory().getItem(pearl);
  if(bot.getCooldowns().isOnCooldown(stack))return false;
  if(rng.nextInt(20)>s*2)return false;
  hold(pearl);
  look(target.position());
  bot.setXRot(lob(range,target.getY()-bot.getEyeY(),1.5,.03));
  use(InteractionHand.MAIN_HAND);count("pearl");wait=10;busy=true;
  return true;
 }
 private boolean shoot(ServerPlayer target,double s){
  if(s<2||kit!=3&&kit!=7)return false;
  int slot=find(st->st.is(Items.BOW)||st.is(Items.CROSSBOW),true);
  if(slot<0||find(st->st.is(Items.ARROW),false)<0&&!CrossbowItem.isCharged(bot.getInventory().getItem(slot)))return false;
  if(!hold(slot))return false;
  if(bot.getMainHandItem().is(Items.CROSSBOW)&&CrossbowItem.isCharged(bot.getMainHandItem())){release(target);return true;}
  bot.stopUsingItem();use(InteractionHand.MAIN_HAND);
  if(!bot.isUsingItem())return false;
  draw=1;busy=true;
  return true;
 }
 private void drawing(ServerPlayer target,double range,double s){
  busy=true;draw++;
  aimShot(target,range);
  boolean crossbow=bot.getMainHandItem().is(Items.CROSSBOW);
  if(!bot.isUsingItem()||range<5){draw=0;bot.stopUsingItem();weapon();return;}
  if(draw>=(crossbow?27:(int)Math.max(20,30-s))){
   bot.releaseUsingItem();draw=0;
   if(crossbow){if(CrossbowItem.isCharged(bot.getMainHandItem()))release(target);}
   else{count("arrow");wait=4;}
  }
 }
 private void aimShot(ServerPlayer target,double range){
  look(target.getEyePosition());
  bot.setXRot(lob(range,target.getY()+1-bot.getEyeY(),3,.05));
 }
 private void release(ServerPlayer target){
  aimShot(target,bot.position().distanceTo(target.position()));
  use(InteractionHand.MAIN_HAND);count("arrow");wait=4;busy=true;
 }
 /** Mace: jump, wind charge under its feet, then smash you on the way down. */
 private boolean maceCombo(ServerPlayer target,double range,double s){
  if(s<2||range<2||range>5.5||!bot.onGround())return false;
  if(++combo<(int)Math.max(30,130-11*s))return false;
  int wind=find(st->st.is(Items.WIND_CHARGE),true);
  if(wind<0)wind=find(st->st.is(Items.WIND_CHARGE),false);
  if(wind<0||!hold(wind)||bot.getCooldowns().isOnCooldown(bot.getMainHandItem()))return false;
  bot.setXRot(90);use(InteractionHand.MAIN_HAND);count("wind");
  combo=0;air=1;busy=true;
  return true;
 }
 private void flying(ServerPlayer target,double range,boolean close,double s){
  air++;busy=true;
  if(air>4&&bot.onGround()||air>80){air=0;weapon();return;}
  double fall=(double)bot.fallDistance;
  if(bot.getDeltaMovement().y<0&&fall>=1.5&&close){
   // Shield up: the axe stuns it first, then the mace lands in the same tick.
   if(target.isBlocking()&&s>=5){int axe=find(BotKit::axe,true);if(hold(axe)){bot.strike(target);count("axe");}}
   boolean heavy=fall>=4;
   int mace=find(st->st.is(Items.MACE)&&density(st)==heavy,true);
   if(mace<0)mace=find(st->st.is(Items.MACE),true);
   if(hold(mace)){bot.strike(target);count("smash");}
   air=0;wait=4;
  }
 }
 /** Crystal: obsidian next to you, a crystal on it, then it pops it. Each step waits longer at a low skill. */
 private boolean crystal(ServerPlayer target,double range,double s){
  if(s<3||range>5||range<2)return false;
  if(++combo<(int)Math.max(10,70-6*s))return false;
  var w=(ServerLevel)bot.level();
  // The ground under you (you may be in the air after a hit), then the free spot closest to you that the bot can
  // reach. Not one your hitbox or the bot's overlaps: the game won't place a block there.
  BlockPos feet=target.blockPosition();
  for(int i=0;i<3&&w.getBlockState(feet.below()).isAir();i++)feet=feet.below();
  BlockPos best=null;double bestD=1e9;
  for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
   if(dx==0&&dz==0)continue;
   var p=feet.offset(dx,0,dz);
   boolean base=w.getBlockState(p).is(Blocks.OBSIDIAN)||w.getBlockState(p).is(Blocks.BEDROCK);
   boolean empty=w.getBlockState(p).isAir()&&w.getBlockState(p.below()).isSolid()&&!target.getBoundingBox().intersects(new AABB(p))&&!bot.getBoundingBox().intersects(new AABB(p));
   if(!base&&!empty||!w.getBlockState(p.above()).isAir()||!w.getBlockState(p.above(2)).isAir())continue;
   if(bot.getEyePosition().distanceToSqr(Vec3.atCenterOf(p))>4.5*4.5)continue;
   double dist=target.position().distanceToSqr(Vec3.atBottomCenterOf(p))+(base?0:.5);
   if(dist<bestD){bestD=dist;best=p;}
  }
  if(best==null){count("nospot");combo=0;return false;}
  combo=0;crystalAt=best;crystalStep=0;busy=true;
  return true;
 }
 private void crystalStep(ServerPlayer target,double s){
  busy=true;var w=(ServerLevel)bot.level();var p=crystalAt;
  if(++crystalStep<(int)Math.max(1,9-s*.8))return;
  crystalStep=0;
  look(Vec3.atCenterOf(p));
  if(w.getBlockState(p).isAir()){
   if(!hold(find(st->st.is(Items.OBSIDIAN),false))){crystalAt=null;return;}
   bot.getMainHandItem().getItem().useOn(new UseOnContext(bot,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(p.below()).add(0,.5,0),Direction.UP,p.below(),false)));
   swing();
   if(w.getBlockState(p).isAir()){crystalAt=null;count("obsidianfail");}else count("obsidian");
   return;
  }
  var box=new AABB(p.above()).inflate(.5);
  var crystals=w.getEntities((Entity)null,box,e->e.getType()==EntityTypes.END_CRYSTAL);
  if(crystals.isEmpty()){
   if(!hold(find(st->st.is(Items.END_CRYSTAL),false))){crystalAt=null;return;}
   bot.getMainHandItem().getItem().useOn(new UseOnContext(bot,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(p).add(0,.5,0),Direction.UP,p,false)));
   swing();
   if(w.getEntities((Entity)null,box,e->e.getType()==EntityTypes.END_CRYSTAL).isEmpty()){crystalAt=null;count("placefail");}else count("placed");
   return;
  }
  look(crystals.get(0).position());
  bot.strike(crystals.get(0));count("crystal");
  crystalAt=null;wait=3;
 }
 static boolean density(ItemStack s){
  for(var e:s.getEnchantments().keySet())if(e.is(net.minecraft.world.item.enchantment.Enchantments.DENSITY))return true;
  return false;
 }
}
