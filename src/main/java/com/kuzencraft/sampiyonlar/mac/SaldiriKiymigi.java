package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Larva Açlığı kıymığı (LoL Hunger of the Void → Voidmite): dost takımın koridorundan yürüyüp yalnızca en yakın rakip
 * yapıya saldırır. Yakın minyonun taban canı/SG'si, %40 saldırı hızı, %150 hız; vuruşları çağıranın Larva Dokunuşu'nu
 * uygular. Dış/iç kuleye gidiyorsa 5 sn'de 100 can kaybeder. Baron Eli'nde yakın minyon gibi güçlenir. Değerler
 * {@code epik.larva.aclik}.
 */
public class SaldiriKiymigi extends Minyon {
	/** Çağıran şampiyon (Larva Dokunuşu onun). */
	public UUID sahip;

	public SaldiriKiymigi(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
	}

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("larva").getAsJsonObject("aclik");
	}

	/** {@code kur(YAKIN, ...)} sonrası: yakın minyonun o anki değerlerinden kendi istatistikleri. */
	void kiymikKur() {
		JsonObject a = veri();
		double yakinHiz = LolVeri.minyonlar().getAsJsonObject("turler").getAsJsonObject("yakin").get("saldiriHizi").getAsDouble();
		ozelKur(getMaxHealth() * a.get("canOrani").getAsDouble(), sg() * a.get("sgOrani").getAsDouble(), 0, 0,
				a.get("menzil").getAsDouble(), yakinHiz * a.get("saldiriHiziOrani").getAsDouble());
		getAttribute(Attributes.SCALE).setBaseValue(1.6);
		setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
	}

	@Override
	protected boolean sadeceYapi() {
		return true;
	}

	@Override
	public double lolHiz() {
		return super.lolHiz() * veri().get("hizOrani").getAsDouble();
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		// Dış/iç kuleye gidiyorsa erir
		JsonObject a = veri();
		if (tickCount % (int) Math.round(a.get("erimeAraligi").getAsDouble() * 20) == 0 && tickCount > 0
				&& hedef() instanceof VadiYapisi y && (y.tur() == VadiYapisi.Tur.DIS || y.tur() == VadiYapisi.Tur.IC)) {
			setHealth((float) (getHealth() - a.get("erime").getAsDouble()));
			if (getHealth() <= 0) kill(level);
		}
	}

	@Override
	protected void olunce(DamageSource kaynak) {
		// Ödül 1 altın; minyon son vuruşu sayılmaz
		if (kaynak.getEntity() instanceof ServerPlayer p && Mac.katilimciMi(p)) Dukkan.altinVer(p, veri().get("altin").getAsInt(), Dukkan.bas(this));
		Larvalar.kiymikOldu(this);
	}
}
