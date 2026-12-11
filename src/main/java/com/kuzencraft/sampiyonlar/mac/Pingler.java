package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.DurumPingPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ping (LoL'deki gibi): oyuncu baktığı yeri ya da birimi işaretler; yalnız takım arkadaşları (kendisi dahil) görür:
 * dünyada simge + kısa ses, minimapte simge ({@code GorselEfekt.ping} → istemcide {@code efekt.PingGorseli}), sohbette
 * "Ad: Tehlike!" satırı. Sunucu doğrular: takımsız oyuncu ping atamaz, rakibe hiçbir şey gitmez, sisteki (takımın
 * görmediği) birim işaretlenemez (yalnız yer pinglenir), spam sınırı ({@link #SINIR} pingi {@link #PENCERE} tick'te).
 * Rakip birim (şampiyon, yapı, minyon, canavar) üstüne genel ping "Saldır: ad" olur.
 */
public final class Pingler {
	public static final int GENEL = 0, TEHLIKE = 1, GERI_CEKIL = 2, GELIYORUM = 3, KAYIP = 4, YARDIM = 5, TOTEM = 6, SALDIR = 7,
			ITTIR = 8, HEPSI_GIR = 9, GORUS_YOK = 10, GORUS_TEMIZLENDI = 11;
	/** Çeviri anahtarı ekleri (sampiyonlar.ping.tur.<ek>), türe göre. */
	public static final String[] ADLAR = {"genel", "tehlike", "geri_cekil", "geliyorum", "kayip", "yardim", "totem", "saldir",
			"ittir", "hepsi_gir", "gorus_yok", "gorus_temizlendi"};
	/** LoL'deki gibi: kısa sürede çok ping atılınca bir süre susturulur. 5 sn'de en çok 6 ping. */
	public static final int SINIR = 6, PENCERE = 100;
	/** Ping atılan nokta oyuncudan en çok bu kadar uzakta olabilir (blok). */
	public static final double MENZIL = 320;

	private static final Map<UUID, ArrayDeque<Integer>> GECMIS = new HashMap<>();
	private static final Map<UUID, Set<String>> SUSTURMA = new HashMap<>();
	/** Testler için: sunucunun kabul ettiği ping sayısı. */
	public static int kabul;
	/** Testler için: son pingi fiilen alan takım arkadaşı sayısı (susturma sonrası). */
	public static int sonTeslimSayisi;
	/** Testler için: son üretilen durum pingi satırı. */
	public static Component sonDurumMesaji;

	private Pingler() {}

	/**
	 * Pingi doğrular ve takıma yollar.
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String gonder(ServerPlayer p, int tur, Vec3 konum, int hedefId) {
		String takim = Mac.katilimciTakimi(p); // maç sürerken yalnız kadro: eski takımı kalmış maç dışı oyuncu takımsızdır (M1)
		if (takim == null) return Ceviri.kod("sampiyonlar.ping.takimsiz");
		if (tur < 0 || tur >= ADLAR.length || konum == null || !Double.isFinite(konum.x + konum.y + konum.z)) return null;
		if (konum.distanceToSqr(p.position()) > MENZIL * MENZIL) return null;
		MinecraftServer server = p.level().getServer();
		if (spamEngeli(server, p)) return Ceviri.kod("sampiyonlar.ping.spam");

		// Birim: aynı dünyada, yaşıyor ve takım onu görüyor (sisteki rakip işaretlenemez)
		Entity hedef = hedefId >= 0 ? p.level().getEntity(hedefId) : null;
		if (!(hedef instanceof LivingEntity le) || !le.isAlive() || hedef.isSpectator() || hedef.distanceToSqr(p) > MENZIL * MENZIL
				|| !Sis.izleyenAlir(p, hedef)) {
			hedef = null;
		}
		if (hedef != null) {
			konum = hedef.position();
			if (tur == GENEL && !takim.equals(takimi(hedef))) tur = SALDIR;
		}
		kabul++;
		Component satir = sohbet(p, tur, hedef);
		int teslim = 0;
		for (ServerPlayer o : alicilar(server, takim)) {
			if (susturduMu(o.getUUID(), p.getScoreboardName())) continue;
			teslim++;
			GorselEfekt.ping(o, konum, tur, hedef == null ? -1 : hedef.getId(), p.getId());
			o.sendSystemMessage(satir);
		}
		sonTeslimSayisi = teslim;
		return null;
	}

	/**
	 * Durum pingini sunucuda hesaplar ve yalnız takıma yollar (istemci sayısına güvenilmez).
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String durumPingi(ServerPlayer p, int kategori, int indeks, String ekId) {
		String takim = Mac.katilimciTakimi(p);
		if (takim == null) return Ceviri.kod("sampiyonlar.ping.takimsiz");
		Component satir = durumSatiri(p, kategori, indeks, ekId);
		if (satir == null) return null;
		MinecraftServer server = p.level().getServer();
		if (spamEngeli(server, p)) return Ceviri.kod("sampiyonlar.ping.spam");
		kabul++;
		sonDurumMesaji = satir;
		int teslim = 0;
		for (ServerPlayer o : alicilar(server, takim)) {
			if (susturduMu(o.getUUID(), p.getScoreboardName())) continue;
			teslim++;
			o.sendSystemMessage(satir);
		}
		sonTeslimSayisi = teslim;
		return null;
	}

	private static boolean spamEngeli(MinecraftServer server, ServerPlayer p) {
		int simdi = server.getTickCount();
		ArrayDeque<Integer> g = GECMIS.computeIfAbsent(p.getUUID(), u -> new ArrayDeque<>());
		while (!g.isEmpty() && simdi - g.peekFirst() >= PENCERE) g.pollFirst();
		if (g.size() >= SINIR) return true;
		g.addLast(simdi);
		return false;
	}

	private static Component durumSatiri(ServerPlayer p, int kategori, int indeks, String ekId) {
		return switch (kategori) {
			case DurumPingPayload.YETENEK -> {
				PlayerState s = indeks < 0 || indeks > 3 ? null : AbilityManager.yuvaDurumu(p, indeks); // ödünç kitte yuvanın sahibi
				if (s == null || s.sampiyon == null) yield null;
				Component ad = Ceviri.yetenekAdi(s.sampiyon, indeks);
				if (!s.ogrenildi(indeks)) {
					yield Component.translatable("sampiyonlar.ping.durum.yetenek_ogrenilmedi", p.getName(), ad).withStyle(ChatFormatting.GRAY);
				}
				int kalan = s.sayaclar[indeks];
				yield kalan > 0
						? Component.translatable("sampiyonlar.ping.durum.yetenek_bekleme", p.getName(), ad, String.valueOf((kalan + 19) / 20))
								.withStyle(ChatFormatting.YELLOW)
						: Component.translatable("sampiyonlar.ping.durum.yetenek_hazir", p.getName(), ad).withStyle(ChatFormatting.AQUA);
			}
			case DurumPingPayload.BUYU -> {
				if (indeks < 0 || indeks > 1) yield null;
				String[] buyuler = SihirdarBuyuleri.etkin(p);
				Component ad = Ceviri.buyuAdi(buyuler[indeks]);
				long kalan = SihirdarBuyuleri.durumKalanTick(p, indeks);
				yield kalan > 0
						? Component.translatable("sampiyonlar.ping.durum.buyu_bekleme", p.getName(), ad, String.valueOf((kalan + 19) / 20))
								.withStyle(ChatFormatting.YELLOW)
						: Component.translatable("sampiyonlar.ping.durum.buyu_hazir", p.getName(), ad).withStyle(ChatFormatting.AQUA);
			}
			case DurumPingPayload.ESYA -> {
				String esyaId = ekId != null && !ekId.isEmpty() ? ekId : Dukkan.hedef(p);
				JsonObject esya = esyaId == null || esyaId.isEmpty() ? null : LolVeri.esya(esyaId);
				Mac.Istatistik ist = Mac.istatistik(p);
				if (esya == null || Dukkan.dukkandaYok(esya) || ist == null) yield null;
				int fiyat = Dukkan.fiyat(esyaId, ist.esyalar.subList(0, Dukkan.yuvaSayisi(ist)));
				int eksik = Math.max(0, fiyat - ist.altin);
				Component ad = Ceviri.esyaAdi(esyaId);
				yield eksik == 0
						? Component.translatable("sampiyonlar.ping.durum.esya_hazir", p.getName(), ad).withStyle(ChatFormatting.GOLD)
						: Component.translatable("sampiyonlar.ping.durum.esya_eksik", p.getName(), ad, String.valueOf(eksik))
								.withStyle(ChatFormatting.GOLD);
			}
			case DurumPingPayload.OBJE -> {
				if (indeks < 0 || indeks > 2) yield null;
				String anahtar = indeks == 0 ? "ejderha" : indeks == 1 ? "baron" : "gozcu";
				Component ad = Component.translatable("sampiyonlar.ping.ad." + anahtar);
				boolean canli = switch (indeks) {
					case 0 -> Epikler.ejder() != null && Epikler.ejder().isAlive();
					case 1 -> Epikler.baron() != null && Epikler.baron().isAlive();
					default -> Gozcu.gozcu() != null && Gozcu.gozcu().isAlive();
				};
				if (canli) yield Component.translatable("sampiyonlar.ping.durum.obje_hayatta", p.getName(), ad).withStyle(ChatFormatting.GREEN);
				int dogacak = switch (indeks) {
					case 0 -> Epikler.ejderDogacak();
					case 1 -> Epikler.baronDogacak();
					default -> Gozcu.dogacak();
				};
				if (dogacak > 0) {
					int sn = (dogacak + 19) / 20;
					String sure = sn / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", sn % 60);
					yield Component.translatable("sampiyonlar.ping.durum.obje_doguyor", p.getName(), ad, sure).withStyle(ChatFormatting.YELLOW);
				}
				yield Component.translatable("sampiyonlar.ping.durum.obje_yok", p.getName(), ad).withStyle(ChatFormatting.GRAY);
			}
			case DurumPingPayload.CAN_MANA -> {
				int canYuzde = (int) Math.round(100.0 * p.getHealth() / Math.max(1.0, p.getMaxHealth()));
				PlayerState s = AbilityManager.durum(p);
				if (s != null && s.statlar != null && s.statlar.veri.kaynak != LolVeri.Kaynak.YOK && s.statlar.maxMana() > 0) {
					int kaynakYuzde = (int) Math.round(100.0 * s.statlar.mana / s.statlar.maxMana());
					yield Component.translatable("sampiyonlar.ping.durum.can_kaynak", p.getName(),
							String.valueOf(canYuzde), String.valueOf(kaynakYuzde)).withStyle(ChatFormatting.AQUA);
				}
				yield Component.translatable("sampiyonlar.ping.durum.can", p.getName(), String.valueOf(canYuzde))
						.withStyle(ChatFormatting.AQUA);
			}
			case DurumPingPayload.TAB_OYUNCU -> tabDurumSatiri(p, indeks, ekId);
			default -> null;
		};
	}

	/** Pingi alacak oyuncular: aynı takımdakiler (gönderen dahil). Rakip ve takımsız (izleyici) almaz. */
	public static List<ServerPlayer> alicilar(MinecraftServer server, String takim) {
		List<ServerPlayer> r = new ArrayList<>();
		for (ServerPlayer o : server.getPlayerList().getPlayers()) {
			if (takim.equals(Mac.katilimciTakimi(o))) r.add(o);
		}
		return r;
	}

	/** Sohbet satırı: "Ad: Tehlike!" ya da "Ad: Saldır → Kule". */
	public static MutableComponent sohbet(ServerPlayer p, int tur, Entity hedef) {
		MutableComponent tm = Component.translatable("sampiyonlar.ping.tur." + ADLAR[tur]);
		MutableComponent m = hedef == null
				? Component.translatable("sampiyonlar.ping.sohbet", p.getName(), tm)
				: Component.translatable("sampiyonlar.ping.sohbet_hedef", p.getName(), tm, ad(hedef));
		return m.withStyle(tur == SALDIR || tur == TEHLIKE || tur == GERI_CEKIL || tur == HEPSI_GIR || tur == GORUS_YOK
				? ChatFormatting.RED : ChatFormatting.AQUA);
	}

	/** Birimin pingde görünen adı (şampiyon adı, yapı, canavar...). */
	public static MutableComponent ad(Entity e) {
		if (e instanceof ServerPlayer o) {
			var d = AbilityManager.asilDurum(o);
			return d != null && d.sampiyon != null ? Ceviri.sampiyonAdi(d.sampiyon) : o.getName().copy();
		}
		String k;
		if (e instanceof Kukla) k = "kukla";
		else if (e instanceof Kule) k = "kule";
		else if (e instanceof Inhibitor) k = "inhibitor";
		else if (e instanceof Nexus) k = "nexus";
		else if (e instanceof Minyon) k = "minyon";
		else if (e instanceof Totem t) k = t.kontrol() ? "kontrol_totemi" : "totem";
		else if (e instanceof EpikCanavar c) k = c.tur().startsWith("ejder:") || c.tur().equals("kadim") ? "ejderha"
				: c.tur().equals("baron") ? "baron" : "epik";
		else if (e instanceof NehirYengeci) k = "yengec";
		else if (e instanceof OrmanCanavari) k = "canavar";
		else return e.getName().copy();
		return Component.translatable("sampiyonlar.ping.ad." + k);
	}

	/** Birimin takımı (oyuncu, minyon, yapı, totem; diğerleri skor tablosundan; tarafsız canavar null). */
	public static String takimi(Entity e) {
		if (e instanceof ServerPlayer o) return Takimlar.takimi(o);
		if (e instanceof Minyon m) return m.takim();
		if (e instanceof Totem t) return t.takim();
		if (e instanceof VadiYapisi y) return y.takim();
		return Gecitler.takimi(e);
	}

	/** Tab tıklama durum pingi: dostta canlı R / eşya, rakipte yalnızca SonGorulen seviye ve eşya (hile önlemi). */
	private static Component tabDurumSatiri(ServerPlayer p, int indeks, String ekId) {
		if (ekId == null || ekId.isEmpty()) return null;
		MinecraftServer server = p.level().getServer();
		TabloPayload.Satir satir = null;
		for (TabloPayload.Satir s : Mac.tabloSatirlari(server, p)) {
			if (ekId.equals(s.ad())) {
				satir = s;
				break;
			}
		}
		if (satir == null) return null;
		int benimTakim = Takimlar.MAVI.equals(Mac.katilimciTakimi(p)) ? 0 : 1;
		boolean dost = satir.takim() == benimTakim;
		if (indeks >= 0 && indeks < TabloPayload.ESYA_YUVASI) {
			String esyaId = indeks < satir.esyalar().size() ? satir.esyalar().get(indeks) : "";
			if (esyaId == null || esyaId.isEmpty() || LolVeri.esya(esyaId) == null) return null;
			return Component.translatable("sampiyonlar.ping.durum.tab_esya", p.getName(), satir.ad(), Ceviri.esyaAdi(esyaId))
					.withStyle(dost ? ChatFormatting.AQUA : ChatFormatting.GOLD);
		}
		if (indeks < 0 && dost) {
			ServerPlayer hedef = server.getPlayerList().getPlayerByName(ekId);
			int kalanSn;
			boolean ogrenildi;
			if (hedef != null) {
				PlayerState hs = AbilityManager.durum(hedef);
				ogrenildi = hs != null && hs.ogrenildi(3);
				kalanSn = ogrenildi ? (hs.sayaclar[3] + 19) / 20 : -1;
			} else {
				ogrenildi = satir.ultiSn() >= 0;
				kalanSn = satir.ultiSn();
			}
			if (!ogrenildi) {
				return Component.translatable("sampiyonlar.ping.durum.tab_ulti_ogrenilmedi", p.getName(), satir.ad())
						.withStyle(ChatFormatting.GRAY);
			}
			return kalanSn > 0
					? Component.translatable("sampiyonlar.ping.durum.tab_ulti_bekleme", p.getName(), satir.ad(), String.valueOf(kalanSn))
							.withStyle(ChatFormatting.YELLOW)
					: Component.translatable("sampiyonlar.ping.durum.tab_ulti_hazir", p.getName(), satir.ad())
							.withStyle(ChatFormatting.AQUA);
		}
		if (indeks < 0) {
			return Component.translatable("sampiyonlar.ping.durum.tab_rakip_kayip", p.getName(), satir.ad(),
					String.valueOf(satir.seviye())).withStyle(ChatFormatting.YELLOW);
		}
		return null;
	}

	/** Bir oyuncunun hedef oyuncudan gelen pingleri susturmasını ayarla (maç sonunda sıfırlanır). */
	public static void sustur(ServerPlayer p, String hedefAd, boolean sustur) {
		if (p == null || hedefAd == null || hedefAd.isBlank() || p.getScoreboardName().equals(hedefAd)) return;
		if (sustur) SUSTURMA.computeIfAbsent(p.getUUID(), u -> new HashSet<>()).add(hedefAd);
		else {
			Set<String> s = SUSTURMA.get(p.getUUID());
			if (s != null) {
				s.remove(hedefAd);
				if (s.isEmpty()) SUSTURMA.remove(p.getUUID());
			}
		}
	}

	public static boolean susturduMu(UUID alici, String gonderenAd) {
		if (alici == null || gonderenAd == null || gonderenAd.isEmpty()) return false;
		Set<String> s = SUSTURMA.get(alici);
		return s != null && s.contains(gonderenAd);
	}

	/** Oyuncu çıkınca / testler. */
	public static void sifirla(UUID u) {
		GECMIS.remove(u);
		SUSTURMA.remove(u);
	}

	public static void sifirla() {
		GECMIS.clear();
		SUSTURMA.clear();
	}

	static {
		MacDurumu.sunucuDurunca("Pingler", Pingler::sifirla);
		MacDurumu.kaydet("Pingler.susturma", SUSTURMA::clear);
		MacDurumu.kanca("Pingler.kabul", () -> {
			kabul = 0;
			sonTeslimSayisi = 0;
			sonDurumMesaji = null;
		});
	} // sıfırlama defteri
}
