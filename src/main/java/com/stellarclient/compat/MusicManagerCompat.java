package com.stellarclient.compat;

//? if =1.21.5 {
/*// 26.x's MusicManager.getCurrentMusicTranslationKey on 1.21.5's MusicManager (injected by Loom, added at runtime by
// mixin.compat.MusicManagerCompatMixin). 1.21.5 music has no track names, so there is never one to show.
public interface MusicManagerCompat {
	default String getCurrentMusicTranslationKey() {
		return null;
	}
}
*///?}
