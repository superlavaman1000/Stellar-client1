package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.stellarclient.compat.input.KeyEvent;
import com.stellarclient.compat.input.MouseButtonEvent;
import net.minecraft.client.KeyMapping;

// 1.21.9's KeyMapping.matches(KeyEvent) / matchesMouse(MouseButtonEvent) on 1.21.5's KeyMapping (injected by Loom,
// added at runtime by mixin.compat.KeyMappingCompatMixin).
public interface KeyMappingCompat {
	default boolean matches(KeyEvent event) {
		return ((KeyMapping) (Object) this).matches(event.key(), event.keycode());
	}

	default boolean matchesMouse(MouseButtonEvent event) {
		return ((KeyMapping) (Object) this).matchesMouse(event.button());
	}
}
*///?}
