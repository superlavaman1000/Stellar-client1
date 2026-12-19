package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;

public interface ChatComponentCompat {
	default void addClientSystemMessage(Component message) {
		((ChatComponent) (Object) this).addMessage(message);
	}
}
*///?}
