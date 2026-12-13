package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ModNetworking {
	private ModNetworking() {}

	public static void init() {
		PaketSiniri.init();
		SurumKontrol.init();
		// Vadi kalkanı K2 (Ar-Ge 14): ayarlar, kapsam (ağ duvarı + bilgi satırı/harita kodları), istemci katman ayarı
		com.kuzencraft.sampiyonlar.mac.kalkan.KalkanAyari.init();
		com.kuzencraft.sampiyonlar.mac.kalkan.KalkanKapsami.init();
		PayloadTypeRegistry.clientboundPlay().register(KalkanPayload.TYPE, KalkanPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(YetenekKullanPayload.TYPE, YetenekKullanPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(YetenekBirakPayload.TYPE, YetenekBirakPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(SecimPayload.TYPE, SecimPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DurumPayload.TYPE, DurumPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EfektPayload.TYPE, EfektPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(EkranAcPayload.TYPE, EkranAcPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SecimDurumPayload.TYPE, SecimDurumPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SisPayload.TYPE, SisPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GorselPayload.TYPE, GorselPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MacPayload.TYPE, MacPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TabloPayload.TYPE, TabloPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ObjektifPayload.TYPE, ObjektifPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MacSonuPayload.TYPE, MacSonuPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(GeribildirimDurumPayload.TYPE, GeribildirimDurumPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GeribildirimPayload.TYPE, GeribildirimPayload.CODEC);
		PaketSiniri.al(GeribildirimPayload.TYPE, com.kuzencraft.sampiyonlar.mac.Geribildirim::paketAl);
		// Maç verisi paylaşım seçimi (iki yönlü: istemci bildirir, /mineleague veri ac|kapat istemciye yazdırır)
		PayloadTypeRegistry.clientboundPlay().register(VeriTercihiPayload.TYPE, VeriTercihiPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(VeriTercihiPayload.TYPE, VeriTercihiPayload.CODEC);
		PaketSiniri.al(VeriTercihiPayload.TYPE, com.kuzencraft.sampiyonlar.mac.MacVerisi::tercihAl);
		// Ar-Ge 13: Vadi'yi gerçek dünyaya yerleştirme (kalıp önizlemesi)
		PayloadTypeRegistry.clientboundPlay().register(KalipAcPayload.TYPE, KalipAcPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(KalipOnayPayload.TYPE, KalipOnayPayload.CODEC);
		PaketSiniri.al(KalipOnayPayload.TYPE, com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim::kalipOnayi);
		PayloadTypeRegistry.clientboundPlay().register(VadiAlaniPayload.TYPE, VadiAlaniPayload.CODEC); // Vadi alanı (aşama A)
		PayloadTypeRegistry.clientboundPlay().register(StatPayload.TYPE, StatPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OtomatikSaldiriPayload.TYPE, OtomatikSaldiriPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(VurusPayload.TYPE, VurusPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OlumsuzPayload.TYPE, OlumsuzPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(CubukPayload.TYPE, CubukPayload.CODEC); // can çubuğu: seviye + kaynak
		PayloadTypeRegistry.clientboundPlay().register(GorunumPayload.TYPE, GorunumPayload.CODEC); // Ar-Ge 23: halkalar, KK çubuğu, can çubuğu, sabır
		PayloadTypeRegistry.clientboundPlay().register(SonVurusPayload.TYPE, SonVurusPayload.CODEC); // son vuruş göstergesi (düz vuruş hasarı)
		PayloadTypeRegistry.clientboundPlay().register(SavasSayisiPayload.TYPE, SavasSayisiPayload.CODEC); // Ar-Ge 23 A4: uçan savaş sayıları
		PayloadTypeRegistry.clientboundPlay().register(HasarYonuPayload.TYPE, HasarYonuPayload.CODEC); // Ar-Ge 27 C: hasar parlaması + yön
		PayloadTypeRegistry.clientboundPlay().register(GorunumEkraniPayload.TYPE, GorunumEkraniPayload.CODEC); // Ar-Ge 27 C: /mineleague gorunum
		PayloadTypeRegistry.clientboundPlay().register(IstatistikPayload.TYPE, IstatistikPayload.CODEC); // istatistik kutusu
		PayloadTypeRegistry.serverboundPlay().register(IncelePayload.TYPE, IncelePayload.CODEC); // incelenen birim
		PayloadTypeRegistry.clientboundPlay().register(EtkiPayload.TYPE, EtkiPayload.CODEC); // etki çubuğu (Ar-Ge 23 A1)
		PayloadTypeRegistry.clientboundPlay().register(TabEkPayload.TYPE, TabEkPayload.CODEC); // Tab: rünler, kule/larva (Ar-Ge 23 A10)
		PayloadTypeRegistry.clientboundPlay().register(IzleyiciPayload.TYPE, IzleyiciPayload.CODEC); // izleyici yayını: 5v5 şerit (Ar-Ge 23 A15)
		PayloadTypeRegistry.serverboundPlay().register(IzleyiciIstekPayload.TYPE, IzleyiciIstekPayload.CODEC); // izleyici: görüş / kamera
		PaketSiniri.al(IzleyiciIstekPayload.TYPE, com.kuzencraft.sampiyonlar.mac.IzleyiciYayini::istek);
		PayloadTypeRegistry.serverboundPlay().register(DereceArtirPayload.TYPE, DereceArtirPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(GeriCagirPayload.TYPE, GeriCagirPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(DukkanPayload.TYPE, DukkanPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BuyuPayload.TYPE, BuyuPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BuyuDurumPayload.TYPE, BuyuDurumPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MacModuPayload.TYPE, MacModuPayload.CODEC); // Ar-Ge 26 aşama 4d
		PaketSiniri.al(BuyuPayload.TYPE, (payload, p) -> {
			if (payload.id().isEmpty()) {
				// Can çubuğuna bakarak nişan (Tutuştur, Bitkinlik, İşaret...): Hedefleme.cubukBaslat doğrular
				try {
					com.kuzencraft.sampiyonlar.champion.Hedefleme.cubukBaslat(p, payload.cubukHedef());
					com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.kullan(p, payload.yuva());
				} finally {
					com.kuzencraft.sampiyonlar.champion.Hedefleme.bitir();
				}
				return;
			}
			String hata = com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.sec(p, payload.yuva(), payload.id());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
			else com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.gonder(p);
		});
		PayloadTypeRegistry.serverboundPlay().register(RunPayload.TYPE, RunPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RunDurumPayload.TYPE, RunDurumPayload.CODEC);
		PaketSiniri.al(RunPayload.TYPE, (payload, p) -> {
			String hata = com.kuzencraft.sampiyonlar.stat.Runler.sec(p, payload.sayfa());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
			else com.kuzencraft.sampiyonlar.stat.Runler.bildir(p);
		});
		PayloadTypeRegistry.clientboundPlay().register(IsinlanmaPayload.TYPE, IsinlanmaPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(IsinlanmaPayload.TYPE, IsinlanmaPayload.CODEC);
		PaketSiniri.al(IsinlanmaPayload.TYPE, (payload, p) ->
				com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.haritadanIsinlan(p, payload.yuva(), payload.hedef()));
		PayloadTypeRegistry.clientboundPlay().register(HaritaHedefPayload.TYPE, HaritaHedefPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(HaritaHedefPayload.TYPE, HaritaHedefPayload.CODEC);
		PaketSiniri.al(HaritaHedefPayload.TYPE, (payload, p) -> com.kuzencraft.sampiyonlar.champion.HaritaHedefi.secildi(p, payload));
		PayloadTypeRegistry.clientboundPlay().register(EnvanterPayload.TYPE, EnvanterPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DukkanMesajPayload.TYPE, DukkanMesajPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MinimapPayload.TYPE, MinimapPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(KampPayload.TYPE, KampPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TozPayload.TYPE, TozPayload.CODEC); // takım renkli toz, tick başına toplu
		PayloadTypeRegistry.clientboundPlay().register(KuleUyariPayload.TYPE, KuleUyariPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(DuyuruPayload.TYPE, DuyuruPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OlumOzetiPayload.TYPE, OlumOzetiPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(RolPayload.TYPE, RolPayload.CODEC);
		PaketSiniri.al(RolPayload.TYPE, (payload, p) -> {
			String hata = com.kuzencraft.sampiyonlar.mac.Roller.sec(p, payload.rol());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
		});
		PaketSiniri.al(DukkanPayload.TYPE, (payload, p) -> {
			// Hedefin sıradaki parçası (alınınca adı mesajda)
			String parca = payload.islem() == DukkanPayload.HEDEF_AL ? com.kuzencraft.sampiyonlar.mac.Dukkan.hedefParcasi(p) : null;
			String hata = switch (payload.islem()) {
				case DukkanPayload.AL -> com.kuzencraft.sampiyonlar.mac.Dukkan.satinAl(p, payload.id());
				case DukkanPayload.SAT -> com.kuzencraft.sampiyonlar.mac.Dukkan.sat(p, payload.yuva());
				case DukkanPayload.KULLAN -> {
					// Can çubuğuna bakarak nişan (hedefli eşya etkinleri: Şövalye Andı, Arıt...): Hedefleme.cubukBaslat doğrular
					try {
						com.kuzencraft.sampiyonlar.champion.Hedefleme.cubukBaslat(p, payload.cubukHedef());
						yield com.kuzencraft.sampiyonlar.mac.Dukkan.kullan(p, payload.yuva());
					} finally {
						com.kuzencraft.sampiyonlar.champion.Hedefleme.bitir();
					}
				}
				case DukkanPayload.GERI_AL -> com.kuzencraft.sampiyonlar.mac.Dukkan.geriAl(p);
				case DukkanPayload.HEDEF -> com.kuzencraft.sampiyonlar.mac.Dukkan.hedefSec(p, payload.id());
				case DukkanPayload.HEDEF_AL -> com.kuzencraft.sampiyonlar.mac.Dukkan.hedefParcasiAl(p);
				default -> null;
			};
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
			// Dükkan ekranı açıkken eylem çubuğu görünmüyor: sonucu ekrana da bildir
			if (payload.islem() != DukkanPayload.KULLAN && ServerPlayNetworking.canSend(p, DukkanMesajPayload.TYPE)) {
				String ad = com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.esya." + (parca != null ? parca : payload.id()));
				String hedef = com.kuzencraft.sampiyonlar.mac.Dukkan.hedef(p);
				ServerPlayNetworking.send(p, new DukkanMesajPayload(hata == null, hata != null ? hata
						: payload.islem() == DukkanPayload.AL || payload.islem() == DukkanPayload.HEDEF_AL ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.alindi", ad)
						: payload.islem() == DukkanPayload.HEDEF ? (hedef.isEmpty() ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.hedef_kalkti")
								: com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.hedef_secildi", com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.esya." + hedef)))
						: payload.islem() == DukkanPayload.GERI_AL ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.geri_alindi")
						: com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.satildi")));
			}
		});
		// Ping: sunucu doğrular, yalnız takıma yollar (mac.Pingler)
		PayloadTypeRegistry.serverboundPlay().register(PingPayload.TYPE, PingPayload.CODEC);
		PaketSiniri.al(PingPayload.TYPE, (payload, p) -> {
			String hata = com.kuzencraft.sampiyonlar.mac.Pingler.gonder(p, payload.tur(),
					new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z()), payload.hedef());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
		});
		PayloadTypeRegistry.serverboundPlay().register(DurumPingPayload.TYPE, DurumPingPayload.CODEC);
		PaketSiniri.al(DurumPingPayload.TYPE, (payload, p) -> {
			String hata = com.kuzencraft.sampiyonlar.mac.Pingler.durumPingi(p, payload.kategori(), payload.indeks(), payload.ekId());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
		});
		PayloadTypeRegistry.serverboundPlay().register(SusturPayload.TYPE, SusturPayload.CODEC);
		PaketSiniri.al(SusturPayload.TYPE, (payload, p) -> com.kuzencraft.sampiyonlar.mac.Pingler.sustur(p, payload.hedefAd(), payload.sustur()));
		PayloadTypeRegistry.clientboundPlay().register(GeriCagirDurumPayload.TYPE, GeriCagirDurumPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(VurusDurumuPayload.TYPE, VurusDurumuPayload.CODEC); // mermi göstergesi (champion/VurusDurumu)
		PayloadTypeRegistry.clientboundPlay().register(TeslimPayload.TYPE, TeslimPayload.CODEC);
		PaketSiniri.al(GeriCagirPayload.TYPE, (payload, p) -> com.kuzencraft.sampiyonlar.mac.GeriCagir.baslat(p));
		PaketSiniri.al(DereceArtirPayload.TYPE, (payload, p) -> {
			var s = AbilityManager.durum(p);
			if (s == null || s.statlar == null) return;
			String hata = com.kuzencraft.sampiyonlar.stat.StatMotoru.dereceArtir(p, s.statlar, payload.slot());
			if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
		});

		com.kuzencraft.sampiyonlar.champion.YetenekEvrimi.init(); // Parti 20: evrim seçimi (C2S) + evrim HUD durumu (S2C)
		PayloadTypeRegistry.serverboundPlay().register(AntrenmanPayload.TYPE, AntrenmanPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AntrenmanDurumPayload.TYPE, AntrenmanDurumPayload.CODEC);
		PaketSiniri.al(AntrenmanPayload.TYPE, (payload, p) -> com.kuzencraft.sampiyonlar.mac.Antrenman.paketAl(p, payload));
		PaketSiniri.al(YetenekKullanPayload.TYPE, (payload, p) -> AbilityManager.useAbility(p, payload));
		PaketSiniri.al(YetenekBirakPayload.TYPE, (payload, p) -> AbilityManager.tusBirakildi(p, payload.slot()));

		PaketSiniri.al(SecimPayload.TYPE, (payload, p) -> {
					if (com.kuzencraft.sampiyonlar.mac.Mac.yasakta(p)) {
						String hata = com.kuzencraft.sampiyonlar.mac.Mac.yasakla(p, payload.sampiyon(), payload.kilitle());
						if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
					} else if (payload.kilitle() || !com.kuzencraft.sampiyonlar.mac.Mac.secimde(p)) sec(p, payload.sampiyon());
					else onSec(p, payload.sampiyon());
				});
	}

	/** Maç seçiminde karta tıklama: ön seçim (şampiyon verilmez, takım arkadaşları görür). */
	public static void onSec(ServerPlayer oyuncu, String id) {
		String hata = com.kuzencraft.sampiyonlar.mac.Mac.onSecimYap(oyuncu, id);
		if (hata != null) oyuncu.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
	}

	/** Seçim ekranından gelen kesin seçim ("Kilitle"); bilinmeyen kimlikleri yok sayar. Maç seçimindeyse kilitler. */
	public static void sec(ServerPlayer oyuncu, String id) {
		String hata = com.kuzencraft.sampiyonlar.mac.Mac.secimKontrol(oyuncu, id.isEmpty() ? null : ChampionRegistry.get(id));
		if (hata != null) {
			oyuncu.sendSystemMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata).withStyle(net.minecraft.ChatFormatting.RED));
			return;
		}
		if (!id.isEmpty() && com.kuzencraft.sampiyonlar.mac.yerlesim.VadiDisiSampiyon.secimEngellendi(oyuncu)) return; // yerleştirilmiş Vadi'nin dışı
		if (id.isEmpty()) {
			AbilityManager.sampiyonSec(oyuncu, null);
			oyuncu.sendSystemMessage(Component.translatable("sampiyonlar.secim_mesaj.birakildi"));
			return;
		}
		Champion c = ChampionRegistry.get(id);
		if (c == null) return;
		AbilityManager.sampiyonSec(oyuncu, c);
		com.kuzencraft.sampiyonlar.mac.Mac.kilitlendi(oyuncu, c.id());
		oyuncu.sendSystemMessage(Component.translatable("sampiyonlar.secim_mesaj.oldun", com.kuzencraft.sampiyonlar.Ceviri.sampiyonAdi(c), com.kuzencraft.sampiyonlar.Ceviri.yetenekAdlari(c)));
	}

	public static void ekranAc(ServerPlayer oyuncu) {
		if (ServerPlayNetworking.canSend(oyuncu, EkranAcPayload.TYPE)) {
			ServerPlayNetworking.send(oyuncu, EkranAcPayload.INSTANCE);
		} else {
			oyuncu.sendSystemMessage(Component.translatable("sampiyonlar.secim_mesaj.istemci_yok"));
		}
	}
}
