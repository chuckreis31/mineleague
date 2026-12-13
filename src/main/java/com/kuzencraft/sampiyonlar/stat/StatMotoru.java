package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.network.StatPayload;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * İstatistikleri oyuncuya uygular: en yüksek can (LoL canı), hareket hızı (LoL birimi → blok), can/mana yenilenmesi,
 * açlık kapalı. İstemciye HUD için {@link StatPayload} gönderir.
 */
public final class StatMotoru {
	private static final Identifier CAN = Sampiyonlar.id("lol_can");
	private static final Identifier HIZ = Sampiyonlar.id("lol_hiz");
	/** Minecraft'ta koşma hızı (blok/sn), öznitelik 0.1 iken. */
	private static final double KOSMA_HIZI = 5.612;

	private StatMotoru() {}

	public static void tick(ServerPlayer p, PlayerState s) {
		Statlar st = s.statlar;
		if (st == null) return;
		long simdi = p.level().getGameTime();
		st.geciciTemizle(simdi);
		st.puansizUltiyiAyarla(); // Parti 21: Çekiç Mucit'in dönüşümü seviyeyle güçlenir
		uygula(p, st);
		if (p.tickCount % 10 == 0 && p.isAlive() && !p.isSpectator()) {
			// LoL değerleri 5 saniyelik: yarım saniyede 1/10'u
			if (p.getHealth() < p.getMaxHealth()) SavasSayilari.yenilenme(() -> p.heal((float) (st.canYenileme() / 10))); // yenilenme uçan sayı yazmaz (A4)
			st.mana = Math.min(st.maxMana(), st.mana + st.manaYenileme() / 10);
			// Açlık yok (LoL'de yok). Yemek 17: vanilla doğal yenilenme 18'de başlar (4 sn'de 1 can ekliyordu, LoL
			// yenilenmesinin ~%30'u kadar); 7'nin üstünde koşma serbest. Doygunluk 0: hızlı yenilenme de olmasın.
			p.getFoodData().setFoodLevel(17);
			p.getFoodData().setSaturation(0);
		}
		if (p.tickCount % 5 == 0) gonder(p, s);
	}

	/** Öznitelikleri istatistiklere eşitler; can oranı korunur. */
	public static void uygula(ServerPlayer p, Statlar st) {
		AttributeInstance can = p.getAttribute(Attributes.MAX_HEALTH);
		if (can != null) {
			double hedef = st.maxCan() - can.getBaseValue();
			AttributeModifier eski = can.getModifier(CAN);
			if (eski == null || Math.abs(eski.amount() - hedef) > 0.01) {
				float oran = p.getHealth() / Math.max(1, p.getMaxHealth());
				can.removeModifier(CAN);
				can.addTransientModifier(new AttributeModifier(CAN, hedef, AttributeModifier.Operation.ADD_VALUE));
				// Seviye atlamada LoL'deki gibi kazanılan can eklenir; ilk uygulamada oran korunur
				p.setHealth(Math.min(p.getMaxHealth(), eski == null ? p.getMaxHealth() * oran
						: p.getHealth() + (float) Math.max(0, hedef - eski.amount())));
			}
		}
		ayarla(p, Attributes.MOVEMENT_SPEED, HIZ, LolVeri.blok(st.hareketHizi()) / KOSMA_HIZI - 1,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
	}

	private static void ayarla(ServerPlayer p, Holder<Attribute> attr, Identifier id, double miktar, AttributeModifier.Operation op) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst == null) return;
		AttributeModifier eski = inst.getModifier(id);
		if (eski != null && Math.abs(eski.amount() - miktar) < 1.0E-4) return;
		inst.removeModifier(id);
		inst.addTransientModifier(new AttributeModifier(id, miktar, op));
	}

	/** Şampiyon bırakılınca vanilla değerlere dön. */
	public static void birak(ServerPlayer p) {
		AttributeInstance can = p.getAttribute(Attributes.MAX_HEALTH);
		if (can != null && can.getModifier(CAN) != null) {
			float oran = p.getHealth() / Math.max(1, p.getMaxHealth());
			can.removeModifier(CAN);
			p.setHealth(Math.max(1, p.getMaxHealth() * oran));
		}
		AttributeInstance hiz = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (hiz != null) hiz.removeModifier(HIZ);
		if (ServerPlayNetworking.canSend(p, StatPayload.TYPE)) ServerPlayNetworking.send(p, StatPayload.BOS);
		GONDERILEN.unut(p); // istemci artık boş durumda: yeniden seçilen şampiyonun (aynı) statları hemen gitsin
	}

	/** TP ver; seviye atlarsa duyur. */
	public static void tpVer(ServerPlayer p, Statlar st, int miktar) {
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.kadroDisi(p)) return; // maç sürerken kadro dışı oyuncu TP kazanmaz
		st.azamiSeviye = Math.max(st.azamiSeviye, com.kuzencraft.sampiyonlar.mac.RolGorevi.seviyeTavani(p));
		int atlanan = st.tpEkle((int) Math.round(miktar * com.kuzencraft.sampiyonlar.mac.RolGorevi.tpCarpani(p)));
		if (atlanan > 0) {
			uygula(p, st);
			p.sendOverlayMessage(Component.translatable("sampiyonlar.seviye.atladi", st.seviye, st.puan).withStyle(ChatFormatting.GOLD));
			com.kuzencraft.sampiyonlar.mac.Sesler.arayuz(p, com.kuzencraft.sampiyonlar.mac.ModSesleri.SEVIYE_ATLA, 0.7F, 1.0F);
		}
	}

	/** Sabit TP ver (rol görevi TP çarpanı uygulanmaz; ör. Üst katılımda +80 sabit TP). */
	public static void tpVerSabit(ServerPlayer p, Statlar st, int miktar) {
		if (miktar <= 0 || com.kuzencraft.sampiyonlar.mac.Izleyiciler.kadroDisi(p)) return;
		st.azamiSeviye = Math.max(st.azamiSeviye, com.kuzencraft.sampiyonlar.mac.RolGorevi.seviyeTavani(p));
		int atlanan = st.tpEkle(miktar);
		if (atlanan > 0) {
			uygula(p, st);
			p.sendOverlayMessage(Component.translatable("sampiyonlar.seviye.atladi", st.seviye, st.puan).withStyle(ChatFormatting.GOLD));
			com.kuzencraft.sampiyonlar.mac.Sesler.arayuz(p, com.kuzencraft.sampiyonlar.mac.ModSesleri.SEVIYE_ATLA, 0.7F, 1.0F);
		}
	}

	/** Yetenek derecesini artırmayı dener. @return hata mesajı ya da null */
	public static String dereceArtir(ServerPlayer p, Statlar st, int slot) {
		if (slot < 0 || slot > 3) return null;
		if (st.catalSahibi != null) { // ödünç kit (champion/KitOdunc): temel yetenekler kaynağının derecesinde kalır, ulti sahibinin
			if (slot != 3) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.seviye.odunc");
			st.catalEsitle();
			String hata = dereceArtir(p, st.catalSahibi, slot);
			st.catalEsitle();
			return hata;
		}
		if (st.puan <= 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.seviye.puan_yok");
		if (st.derece[slot] >= st.enFazlaDerece(slot)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.seviye.en_ust");
		if (!st.artirilabilir(slot)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod(slot == 3 ? "sampiyonlar.seviye.ulti" : "sampiyonlar.seviye.yuksek_seviye");
		}
		st.derece[slot]++;
		st.puan--;
		com.kuzencraft.sampiyonlar.mac.Sesler.arayuz(p, com.kuzencraft.sampiyonlar.mac.ModSesleri.YETENEK_YUKSELT, 0.6F, 1.0F);
		return null;
	}

	public static void gonder(ServerPlayer p, PlayerState s) {
		if (!ServerPlayNetworking.canSend(p, StatPayload.TYPE)) return;
		Statlar st = s.statlar;
		List<Integer> bedel = new ArrayList<>(4);
		var od = com.kuzencraft.sampiyonlar.champion.KitOdunc.kayit(p); // tek yuva ödüncü (Sylas): ödünç yuvanın bedeli misafirden (0)
		for (int i = 0; i < 4; i++) bedel.add((int) Math.round(manaBedeli(od != null && !od.ayar.tam() ? od.yuvaDurumu(i) : s, i)));
		List<Integer> derece = new ArrayList<>(4);
		for (int d : st.derece) derece.add(d);
		if (st.catalSahibi != null) derece.set(3, st.catalSahibi.derece[3]); // ödünç kit: ulti sahibinin
		// Kaynak çubuğu başın üstündekiyle aynı kuraldan (mana / enerji / akış / pasif yük ya da yok)
		KaynakCubugu.Deger kc = KaynakCubugu.hesapla(p, s);
		int[] pasif = s.sampiyon.pasifBeklemesi(p, s);
		StatPayload paket = new StatPayload(st.seviye, st.tp, LolVeri.sonrakiTp(st.seviye, st.azamiSeviye), st.puan,
				kc.deger(), kc.maks(), kc.tur().ordinal(), derece, bedel,
				(int) Math.round(st.ad()), (int) Math.round(st.ap()), (int) Math.round(st.zirh()), (int) Math.round(st.buyuDirenci()),
				(int) Math.round(st.saldiriHizi() * 100), (int) Math.round(st.hareketHizi()), (int) Math.round(st.menzil()),
				(int) Math.round(OtomatikSaldiri.halkaMenzili(p, s) * 100),
				// Ar-Ge 23 A8: saniyelik yenilenme (canYenileme 5 sn'lik LoL değeri); A7: pasif beklemesi
				(int) Math.round(st.canYenileme() / 5 * 10), kc.tur().bedelli ? (int) Math.round(st.manaYenileme() / 5 * 10) : 0,
				(pasif[0] + 4) / 5 * 5, pasif[1]); // 5 tick'e yuvarlı: bekleme sürerken her tick paket gitmesin
		// Değişmediyse gönderme (Ar-Ge 8 P4); tam değer en geç DegisinceGonder.TAZELE tick'te bir yine gider
		if (GONDERILEN.gerekli(p, paket, p.level().getServer().getTickCount())) ServerPlayNetworking.send(p, paket);
	}

	/** Oyuncuya son giden stat paketi. */
	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder GONDERILEN = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	/** Yeteneğin şu anki derecedeki mana bedeli (veride yoksa 0). */
	public static double manaBedeli(PlayerState s, int slot) {
		LolVeri.Yetenek y = s.yetenekVerisi(slot); // dönüşümlüde şu anki formun yeteneği (Parti 21)
		if (y == null || !y.var("mana") || s.statlar.bedelsiz) return 0; // ödünç kit mana / enerji harcamaz
		return y.mana(s.derece(slot)) * (1 + s.statlar.bonus("manaBedeliArtis")); // Somut Mana: %100 fazla
	}
}
