package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import net.minecraft.world.entity.LivingEntity;

/**
 * Botun şampiyona özel kuralı ({@link BotKurali}): şampiyonun verdiği kuralı bot başına tutar, şampiyon değişince atar ve
 * motorun karar noktalarından ({@code BotYetenek.yetenekDene}, {@code BotZeka.tick}, {@code BotZeka.karar}) çağırır.
 * Kuralı olmayan şampiyonda hepsi etkisizdir.
 */
public final class BotOzel {
	private final BotZeka z;
	private final BotBaglami baglam;
	private Champion sahip;
	private BotKurali kural;

	BotOzel(BotZeka z) {
		this.z = z;
		this.baglam = new BotBaglami(z);
	}

	/** Şu anki şampiyonun kuralı (yoksa null). */
	public BotKurali kural() {
		PlayerState ps = AbilityManager.durum(z.bot);
		Champion c = ps == null ? null : ps.sampiyon;
		if (c != sahip) {
			sahip = c;
			kural = c == null ? null : c.botKurali();
		}
		return kural;
	}

	public BotBaglami baglam() {
		return baglam;
	}

	boolean yetenekOnay(int slot, LivingEntity hedef, PlayerState ps) {
		BotKurali k = kural();
		return k == null || k.yetenekOnay(baglam, slot, hedef);
	}

	boolean kanalda() {
		BotKurali k = kural();
		return k != null && k.kanalda(baglam);
	}

	void tick() {
		BotKurali k = kural();
		if (k != null) k.tick(baglam);
	}

	void karar(BotAlgi a) {
		BotKurali k = kural();
		if (k == null) return;
		baglam.algi = a;
		try {
			k.karar(baglam);
		} finally {
			baglam.algi = null;
		}
	}
}
