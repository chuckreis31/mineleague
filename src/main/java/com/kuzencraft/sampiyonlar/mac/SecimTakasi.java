package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import com.kuzencraft.sampiyonlar.network.SecimTakasPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Takım içi şampiyon takası (Ar-Ge 23 A14; LoL "Swapping", wiki Team drafting): yalnız seçim turları bittikten sonra son
 * hazırlıkta ({@link Mac#sonlandirmada}), iki takım arkadaşı da kilitlemişken. İstek / kabul / ret (lobideki yer değiştirme
 * deseni, {@link Lobi}): istek {@code takasIstekSuresi} sn sürer; son {@code takasKapanis} sn'de istenemez, bekleyenler düşer;
 * reddedilen oyuncuya aynı kişi bu seçimde yeniden istek atamaz (LoL). Bot isteği hemen kabul eder (lobideki gibi).
 * Oyuncu başına bir giden ve bir gelen istek.
 */
public final class SecimTakasi {
	/** {@code kaynak} {@code hedef}'le şampiyon değiştirmek istiyor; {@code bitis} sunucu tick'i. */
	private record Istek(UUID kaynak, UUID hedef, int bitis) {}

	/** Hedef → ona gelen istek. */
	private static final Map<UUID, Istek> ISTEKLER = new HashMap<>();
	/** Reddedilen istekler ("kaynak>hedef"): bu seçimde yinelenemez. */
	private static final Set<String> REDDEDILEN = new HashSet<>();

	private SecimTakasi() {}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(SecimTakasPayload.TYPE, SecimTakasPayload.CODEC);
		PaketSiniri.al(SecimTakasPayload.TYPE, (payload, p) -> {
			String hata = switch (payload.islem()) {
				case SecimTakasPayload.ISTE -> iste(p, payload.hedef());
				case SecimTakasPayload.KABUL -> kabul(p);
				case SecimTakasPayload.RET -> ret(p);
				default -> null;
			};
			if (hata != null) p.sendOverlayMessage(Ceviri.coz(hata).withStyle(ChatFormatting.RED));
		});
	}

	/** Son hazırlıkta takas istenebilir mi (kapanış penceresinde değil)? */
	private static boolean acik() {
		return Mac.sonlandirmada() && Mac.secimKalanTick() > kapanisTick();
	}

	private static int kapanisTick() {
		return (int) Math.round(LolVeri.mac("takasKapanis") * 20);
	}

	/** Takas isteği. @return hata kodu ({@link Ceviri#kod}) ya da null */
	public static String iste(ServerPlayer p, String ad) {
		if (!Mac.sonlandirmada()) return Ceviri.kod("sampiyonlar.secim.takas_yok");
		if (!acik()) return Ceviri.kod("sampiyonlar.secim.takas_kapandi");
		MinecraftServer sv = p.level().getServer();
		ServerPlayer h = sv.getPlayerList().getPlayerByName(ad);
		if (h == null || h == p || !Mac.katilimciMi(h)) return Ceviri.kod("sampiyonlar.secim.takas_oyuncu_yok", ad);
		if (!Objects.equals(Takimlar.takimi(h), Takimlar.takimi(p))) return Ceviri.kod("sampiyonlar.secim.takas_takim_disi", ad);
		String benim = sampiyon(p), onun = sampiyon(h);
		if (benim == null || onun == null) return Ceviri.kod("sampiyonlar.secim.takas_oyuncu_yok", ad);
		if (REDDEDILEN.contains(anahtar(p, h))) return Ceviri.kod("sampiyonlar.secim.takas_reddetti", ad);
		Istek var = ISTEKLER.get(h.getUUID());
		if (var != null && var.kaynak.equals(p.getUUID())) return null; // aynı istek zaten bekliyor
		if (var != null) return Ceviri.kod("sampiyonlar.secim.takas_mesgul", ad);
		ISTEKLER.values().removeIf(i -> i.kaynak.equals(p.getUUID())); // bir giden istek: yenisi eskisinin yerine
		if (h instanceof Bot) {
			takasEt(sv, p, h);
			return null;
		}
		int sure = (int) Math.round(LolVeri.mac("takasIstekSuresi") * 20);
		ISTEKLER.put(h.getUUID(), new Istek(p.getUUID(), h.getUUID(), sv.getTickCount() + sure));
		p.sendSystemMessage(Component.translatable("sampiyonlar.secim.takas_gonderildi", ad).withStyle(ChatFormatting.GRAY));
		h.sendSystemMessage(Component.translatable("sampiyonlar.secim.takas_geldi", p.getScoreboardName(), Ceviri.sampiyonAdi(benim),
				Ceviri.sampiyonAdi(onun)).withStyle(ChatFormatting.YELLOW));
		return null;
	}

	/** Gelen isteği kabul: iki şampiyon yer değiştirir. */
	public static String kabul(ServerPlayer p) {
		Istek i = ISTEKLER.remove(p.getUUID());
		if (i == null) return Ceviri.kod("sampiyonlar.secim.takas_istek_yok");
		MinecraftServer sv = p.level().getServer();
		ServerPlayer k = sv.getPlayerList().getPlayer(i.kaynak);
		if (k == null || !acik() || !Objects.equals(Takimlar.takimi(k), Takimlar.takimi(p)) || sampiyon(k) == null || sampiyon(p) == null) {
			return Ceviri.kod("sampiyonlar.secim.takas_gecersiz");
		}
		takasEt(sv, k, p);
		return null;
	}

	/** Gelen isteği ret: isteyen bu seçimde bu kişiye yeniden istek atamaz (LoL). */
	public static String ret(ServerPlayer p) {
		Istek i = ISTEKLER.remove(p.getUUID());
		if (i == null) return null;
		REDDEDILEN.add(i.kaynak + ">" + i.hedef);
		ServerPlayer k = p.level().getServer().getPlayerList().getPlayer(i.kaynak);
		if (k != null) k.sendSystemMessage(Component.translatable("sampiyonlar.secim.takas_reddedildi", p.getScoreboardName()).withStyle(ChatFormatting.RED));
		return null;
	}

	/** Son hazırlıkta her tick ({@link Mac}): süresi dolan, geçersizleşen ve kapanış penceresindeki istekler düşer. */
	static void tick(MinecraftServer sv) {
		if (ISTEKLER.isEmpty()) return;
		int simdi = sv.getTickCount();
		boolean kapandi = !acik();
		for (Istek i : new ArrayList<>(ISTEKLER.values())) {
			ServerPlayer k = sv.getPlayerList().getPlayer(i.kaynak), h = sv.getPlayerList().getPlayer(i.hedef);
			boolean gecersiz = k == null || h == null;
			if (!gecersiz && !kapandi && simdi < i.bitis) continue;
			ISTEKLER.remove(i.hedef);
			String kod = gecersiz ? "sampiyonlar.secim.takas_gecersiz" : kapandi ? "sampiyonlar.secim.takas_kapandi" : "sampiyonlar.secim.takas_zaman_asimi";
			if (k != null) k.sendSystemMessage(Component.translatable(kod).withStyle(ChatFormatting.GRAY));
			if (h != null && kapandi) h.sendSystemMessage(Component.translatable(kod).withStyle(ChatFormatting.GRAY));
		}
	}

	private static void takasEt(MinecraftServer sv, ServerPlayer a, ServerPlayer b) {
		Champion ca = ChampionRegistry.get(sampiyon(a)), cb = ChampionRegistry.get(sampiyon(b));
		if (ca == null || cb == null) return;
		AbilityManager.sampiyonSec(a, cb);
		AbilityManager.sampiyonSec(b, ca);
		Mac.istatistik(a).onSecim = cb.id();
		Mac.istatistik(b).onSecim = ca.id();
		if (a instanceof Bot ba) Botlar.buyuAta(ba, cb, ba.zeka.rol);
		if (b instanceof Bot bb) Botlar.buyuAta(bb, ca, bb.zeka.rol);
		ISTEKLER.values().removeIf(i -> i.kaynak.equals(a.getUUID()) || i.hedef.equals(a.getUUID()) || i.kaynak.equals(b.getUUID()) || i.hedef.equals(b.getUUID()));
		for (ServerPlayer p : Mac.katilimcilar(sv)) {
			if (!Objects.equals(Takimlar.takimi(p), Takimlar.takimi(a))) continue; // rakip takası görmez
			p.sendSystemMessage(Component.translatable("sampiyonlar.secim.takas_oldu", a.getScoreboardName(), Ceviri.sampiyonAdi(cb),
					b.getScoreboardName(), Ceviri.sampiyonAdi(ca)).withStyle(ChatFormatting.GREEN));
		}
		Mac.secimDurumuGonder(sv);
	}

	/** Kilitli şampiyonu (yoksa null). */
	private static String sampiyon(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		String id = p.getAttached(Sampiyonlar.SECILI_SAMPIYON);
		return s != null && s.kilitli && id != null ? id : null;
	}

	private static String anahtar(ServerPlayer k, ServerPlayer h) {
		return k.getUUID() + ">" + h.getUUID();
	}

	/** Bu oyuncuya gelen isteği gönderenin adı ve kalan saniye ({"", 0} = yok). */
	public static Object[] gelen(ServerPlayer p) {
		Istek i = ISTEKLER.get(p.getUUID());
		return i == null ? new Object[] {"", 0} : new Object[] {ad(p.level().getServer(), i.kaynak), kalanSn(p.level().getServer(), i)};
	}

	/** Bu oyuncunun bekleyen isteğinin hedefi ve kalan saniye ({"", 0} = yok). */
	public static Object[] giden(ServerPlayer p) {
		for (Istek i : ISTEKLER.values()) {
			if (i.kaynak.equals(p.getUUID())) return new Object[] {ad(p.level().getServer(), i.hedef), kalanSn(p.level().getServer(), i)};
		}
		return new Object[] {"", 0};
	}

	private static int kalanSn(MinecraftServer sv, Istek i) {
		return Math.max(0, (i.bitis - sv.getTickCount() + 19) / 20);
	}

	private static String ad(MinecraftServer sv, UUID u) {
		ServerPlayer p = sv.getPlayerList().getPlayer(u);
		return p == null ? "" : p.getScoreboardName();
	}

	/** Testler: bekleyen ve reddedilen istek sayısı. */
	public static int[] sayilar() {
		return new int[] {ISTEKLER.size(), REDDEDILEN.size()};
	}

	/** Testler: bekleyen isteklerin süresini bitirir (bir sonraki tick zaman aşımı). */
	public static void testSureleriBitir(MinecraftServer sv) {
		for (Map.Entry<UUID, Istek> e : ISTEKLER.entrySet()) e.setValue(new Istek(e.getValue().kaynak, e.getValue().hedef, sv.getTickCount()));
	}

	private static void sifirla() {
		ISTEKLER.clear();
		REDDEDILEN.clear();
	}

	static { MacDurumu.kaydet("SecimTakasi", SecimTakasi::sifirla); } // sıfırlama defteri: maç başı/sonu, sunucu duruşu
}
