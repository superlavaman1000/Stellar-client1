package com.stellarclient.practice.dojo;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Breach Swap: you and the bot are held in the air facing each other, the bot in armour with Protection IV. Hit it
 * with the sword (or axe) and swap to the Breach mace on that same hit: the hit keeps the sword's damage, which
 * only changes with the next tick, and gets the mace's Breach, which counts at once, so it cuts through the
 * armour. Swapping in the same tick as the attack is the whole trick, so that is what is judged:
 *  - BREACH SWAP: the mace came into your hand on the tick of the hit.
 *  - TOO SLOW: you were already holding the mace before the hit (a plain mace hit).
 *  - NO SWAP: the sword (or axe) hit without the swap.
 * Each hit is judged on the spot, the bot is healed and you are back on your opening weapon for the next one.
 * Neither of you ever moves: the hold keeps you both in the air the whole time.
 */
final class DrillBreachSwap extends Drill {
 static final int UP=4;
 static final double[] GAPS={2.5,3};
 /** Holding the Breach mace at the end of the last tick, and since when (drill age). */
 boolean maceBefore,judged;
 int maceSince=-1,rest,lastSwaps;
 float bestHit,lastHit=-1;
 DrillBreachSwap(OrbitDrills d){super(d);}
 @Override String id(){return "breachswap";}
 @Override String goal(){return "Held in the air facing the bot: hit with the "+opener()+" and swap to the Breach mace on that same hit.";}
 @Override List<Opt> options(){
  return List.of(
   new Opt("opener","Hit with",0,"The weapon you swap away from as you hit.","Sword","Axe"),
   new Opt("armor","Bot armour",0,"What the Breach has to cut through.","Netherite, Protection IV","Diamond, Protection IV","Netherite, no enchants"),
   new Opt("distance","Gap",0,"How far apart you are held.","2.5 blocks","3 blocks"),
   new Opt("select","After each hit",0,"Back on the opening weapon for the next hit, or keep your slot.","Back to the opener","Keep your slot"),
   RESET);
 }
 String opener(){return opt("opener")==1?"axe":"sword";}
 Item openerItem(){return opt("opener")==1?NETHERITE_AXE:NETHERITE_SWORD;}
 double gap(){return GAPS[opt("distance")];}
 @Override int size(){return 10;}
 /** Judged on the swap's tick alone, so there is nothing for a level to tighten. */
 @Override boolean levels(){return false;}
 @Override void build(){d.put(0,0,0,OrbitDrills.concrete("red"));d.put(0,0,3,OrbitDrills.concrete("lime"));}
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,opt("opener")==1?t.room.items.ench(NETHERITE_AXE,SHARPNESS,5):t.room.items.ench(NETHERITE_SWORD,SHARPNESS,5));
  d.give(1,t.room.items.ench(MACE,BREACH,4));
  d.give(2,opt("opener")==1?NETHERITE_SWORD:NETHERITE_AXE,1);
 }
 @Override void begin(){
  int armor=opt("armor");
  if(bot()==null)d.bot(.5,1+UP,.5,0,armor==1?Armory.DIAMOND:Armory.NETHER,armor!=2,false);
  reset(true);
 }
 void reset(boolean place){
  d.refresh(bot());
  judged=false;rest=0;
  var p=p();
  if(place||opt("select")==0)d.sync();
  maceBefore=holds(p,MACE);maceSince=maceBefore?age:-1;
  if(!place&&d.held()&&d.anchor!=null&&p.position().distanceToSqr(d.anchor)<.01)return;
  var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+UP+1.62,OrbitDrills.Z+.5+gap());
  var at=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+UP+1.2,OrbitDrills.Z+.5);
  d.hold(0,1+UP,gap(),180,pitch(eye,at),0);
 }
 @Override void tick(){
  var p=p();
  boolean mace=holds(p,MACE);
  if(mace&&!maceBefore)maceSince=age;
  maceBefore=mace;
  if(judged&&++rest>=Math.max(12,pause(opt("reset"))))reset(false);
  if(!judged&&age%40==0)d.bar("Hit with the "+opener()+" and swap to the Breach mace on the same hit");
  // Something moved you off the hold (it never should): back into place.
  if(!d.held())reset(true);
 }
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(judged)return;
  judged=true;rest=0;lastHit=dealt;
  String armor=opt("armor")==1?"diamond":"netherite";
  if(holds(p,MACE)&&!maceBefore){
   bestHit=Math.max(bestHit,dealt);lastSwaps++;
   judge(true,"BREACH SWAP",DrillScore.one(dealt)+" damage through "+armor+"   "+opener()+" damage with Breach IV   same-tick swap");
   d.personalBest(id(),streak);
  }else if(holds(p,MACE)){
   int held=maceSince<0?0:now()-maceSince;
   judge(false,"TOO SLOW","You held the mace "+DrillScore.ms(held)+" before the hit: a plain mace hit, "+DrillScore.one(dealt)+" damage. Swap on the hit itself.");
  }else judge(false,"NO SWAP","A plain "+p.getMainHandItem().getHoverName().getString()+" hit, "+DrillScore.one(dealt)+" damage. Swap to the Breach mace as you hit.");
 }
 @Override void offRange(){reset(true);}
 @Override String extra(){return (lastHit>=0?"Last "+DrillScore.one(lastHit)+" dmg":"")+(bestHit>0?"   Best "+DrillScore.one(bestHit):"");}
 @Override String debug(){return "judged="+judged+" maceBefore="+maceBefore+" held="+d.held()+" best="+DrillScore.one(bestHit);}
}
