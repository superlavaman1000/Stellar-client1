package com.stellarclient.practice.dojo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Unit;
final class Protection {
 static boolean protect(ItemStack s){
  if(s.isEmpty()||s.getMaxDamage()<=0)return false;
  if(s.getDamageValue()==0&&s.has(DataComponents.UNBREAKABLE))return false;
  s.setDamageValue(0);s.set(DataComponents.UNBREAKABLE,Unit.INSTANCE);return true;
 }
 static void contents(Container inv){
  boolean changed=false;
  for(int j=0;j<inv.getContainerSize();j++)changed|=protect(inv.getItem(j));
  if(changed)inv.setChanged();
 }
 static void player(ServerPlayer p){
  contents(p.getInventory());protect(p.containerMenu.getCarried());
  for(var slot:p.containerMenu.slots)if(protect(slot.getItem()))slot.setChanged();
 }
}
