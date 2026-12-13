package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.client.BuyuSecimEkrani;
import com.kuzencraft.sampiyonlar.client.LobiEkrani;
import com.kuzencraft.sampiyonlar.client.SecimEkrani;
import com.kuzencraft.sampiyonlar.mac.AramSecimi;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacModu;
import com.kuzencraft.sampiyonlar.network.LobiIslemPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * Ar-Ge 26 aşama 4d: ARAM şampiyon seçimi ({@link AramSecimi}), lobide harita + mod seçimi, büyü seçiminin moda göre süzülmesi.
 * <ol>
 * <li>Lobi (BEKLEME): yönetici mod düğmesi klasik ↔ ARAM ({@code MacModu.secili}), harita işlemi; istemcideki lobi paketi
 * haritayı, harita listesini ve modu taşır. Mod paketi: klasikte ARAM büyüleri (Kar Topu, Berrak Zihin) listelenmez, ARAM'da
 * kapalılar (Çarpma, Işınlanma) listelenmez.</li>
 * <li>Seçim (iki takımda bir oyuncu + iki bot): kartlar 2-3 ve herkeste eşsiz; kart dışı şampiyon alınmaz; ilk seçimde kalan kartlar
 * takım kulübesine; 3 sn geçiş beklemesi; takım arkadaşının kartı gösterimde kilitli, son hazırlıkta {@code kulubeKilidi} sonra açık;
 * rakibin seçimi görünmez; istemci ekranı yalnız kartları + kulübeyi gösterir.</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class AramSecimTest extends AramTabani {
	@Override
	protected void macOncesi() {
		// --- Lobi: mod + harita ---
		s.runOnServer(sv -> sv.getPlayerList().op(oyuncu(sv).nameAndId())); // yönetici: harita/mod düğmeleri
		String ac = s.computeOnServer(sv -> Lobi.ac(sv) + " yetkili=" + Lobi.yetkili(oyuncu(sv)) + " takim=" + Mac.takimKontrol());
		kontrol("lobi açıldı (yönetici)", ac, ac.startsWith("null yetkili=true"));
		c.waitTicks(5);
		s.runOnServer(sv -> Lobi.islem(oyuncu(sv), new LobiIslemPayload(LobiIslemPayload.MOD, "klasik", 0)));
		c.waitTicks(2);
		String mesaj = c.computeOnClient(mc -> LobiEkrani.durum.mesaj());
		kontrol("lobi: mod klasik seçildi", mesaj, s.computeOnServer(sv -> MacModu.secili() == MacModu.KLASIK));
		c.waitTicks(45); // lobi + mod paketleri
		String lobi = c.computeOnClient(mc -> LobiEkrani.durum.harita() + "|" + LobiEkrani.durum.mod() + "|" + LobiEkrani.durum.haritalar());
		kontrol("istemci lobisi: harita aram, mod klasik, iki harita", lobi,
				lobi.startsWith("aram|klasik|") && lobi.contains("sr") && lobi.contains("aram"));
		List<String> klasik = c.computeOnClient(mc -> BuyuSecimEkrani.secilebilirler());
		kontrol("klasikte ARAM büyüsü yok", klasik, !klasik.contains("kar_topu") && !klasik.contains("berrak_zihin") && klasik.contains("carpma"));
		s.runOnServer(sv -> Lobi.islem(oyuncu(sv), new LobiIslemPayload(LobiIslemPayload.MOD, "aram", 0)));
		s.runOnServer(sv -> Lobi.islem(oyuncu(sv), new LobiIslemPayload(LobiIslemPayload.HARITA, "aram", 0)));
		kontrol("lobi: mod aram seçildi", "", s.computeOnServer(sv -> MacModu.secili() == MacModu.ARAM));
		c.waitTicks(45);
		List<String> aram = c.computeOnClient(mc -> BuyuSecimEkrani.secilebilirler());
		kontrol("ARAM'da ARAM büyüleri var, kapalılar yok", aram,
				aram.contains("kar_topu") && aram.contains("berrak_zihin") && !aram.contains("carpma") && !aram.contains("isinlanma"));
		String modIstemci = c.computeOnClient(mc -> LobiEkrani.durum.mod());
		kontrol("istemci lobisi: mod aram", modIstemci, "aram".equals(modIstemci));
		s.runOnServer(sv -> {
			Lobi.kapat(sv, false);
			sv.getPlayerList().deop(oyuncu(sv).nameAndId());
		});
		c.waitTicks(3);
		c.runOnClient(mc -> mc.gui.setScreen(null));

		// --- Seçim için iki bot (mavi takım arkadaşı + kırmızı rakip) ve sabit kart tohumu ---
		s.runOnServer(sv -> {
			AramSecimi.tohum = 26L;
			Botlar.ekle(sv, "mavi", null, com.kuzencraft.sampiyonlar.mac.BotZeka.Zorluk.KOLAY);
			Botlar.ekle(sv, "kirmizi", null, com.kuzencraft.sampiyonlar.mac.BotZeka.Zorluk.KOLAY);
		});
		kontrol("iki bot eklendi", "", s.computeOnServer(sv -> Botlar.hepsi().size() == 2));
	}

	@Override
	protected void secim() {
		kontrol("ARAM seçimi sürüyor (gösterim)", "", s.computeOnServer(sv -> AramSecimi.evre() == AramSecimi.Evre.GOSTERIM));
		// Kartlar: 2-3, üç katılımcıda eşsiz
		String kartlar = s.computeOnServer(sv -> {
			List<List<String>> l = new ArrayList<>();
			l.add(AramSecimi.kartlar(oyuncu(sv).getUUID()));
			for (ServerPlayer b : Botlar.hepsi()) l.add(AramSecimi.kartlar(b.getUUID()));
			Set<String> hepsi = new HashSet<>();
			int toplam = 0;
			boolean sayi = true;
			for (List<String> k : l) {
				hepsi.addAll(k);
				toplam += k.size();
				sayi &= k.size() >= 2 && k.size() <= 3;
			}
			return l + (sayi && hepsi.size() == toplam ? " ok" : " HATA");
		});
		kontrol("kartlar 2-3 ve eşsiz", kartlar, kartlar.endsWith(" ok"));
		// Botlar ilk kartını hemen aldı: mavi botun kalan kartları mavi kulübede, kırmızınınki kırmızıda
		String kulube = s.computeOnServer(sv -> {
			ServerPlayer mavi = null, kirmizi = null;
			for (ServerPlayer b : Botlar.hepsi()) {
				if ("mavi".equals(com.kuzencraft.sampiyonlar.champion.Takimlar.takimi(b))) mavi = b;
				else kirmizi = b;
			}
			if (mavi == null || kirmizi == null) return "bot yok";
			List<String> mk = AramSecimi.kartlar(mavi.getUUID()), kk = AramSecimi.kartlar(kirmizi.getUUID());
			boolean ok = mk.subList(1, mk.size()).equals(AramSecimi.kulube("mavi")) && kk.subList(1, kk.size()).equals(AramSecimi.kulube("kirmizi"))
					&& mk.getFirst().equals(mavi.getAttached(Sampiyonlar.SECILI_SAMPIYON));
			return AramSecimi.kulube("mavi") + " / " + AramSecimi.kulube("kirmizi") + (ok ? " ok" : " HATA");
		});
		kontrol("botun kalan kartları kendi takımının kulübesinde", kulube, kulube.endsWith(" ok"));

		// Kart dışı şampiyon alınmaz; kendi kartı alınır, kalan kartı kulübeye
		String disari = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			for (var ch : ChampionRegistry.all()) {
				if (AramSecimi.kartlar(p.getUUID()).contains(ch.id())) continue;
				String h = Mac.secimKontrol(p, ch);
				return h == null ? "kabul edildi" : h;
			}
			return "?";
		});
		kontrol("kart dışı şampiyon reddedilir", disari, disari.contains("kartin_degil"));
		List<String> benim = s.computeOnServer(sv -> AramSecimi.kartlar(oyuncu(sv).getUUID()));
		String ilk = benim.get(0), ikinci = benim.get(1);
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), ilk));
		String secili = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + AramSecimi.kulube("mavi").contains(ikinci));
		kontrol("ilk kart alındı, ikincisi kulübede", secili, secili.equals(ilk + " true"));
		// 3 sn geçiş beklemesi
		String erken = s.computeOnServer(sv -> Mac.secimKontrol(oyuncu(sv), ChampionRegistry.get(ikinci)));
		kontrol("3 sn dolmadan geçiş reddedilir", erken, erken != null && erken.contains("aram.secim.bekle"));
		String arkadas = s.computeOnServer(sv -> {
			for (String k : AramSecimi.kulube("mavi")) if (!benim.contains(k)) return k;
			return null;
		});
		c.waitTicks(10);
		// İstemci: SecimEkrani ARAM durumu (kartlar + kulübe; takım arkadaşının kartı kilitli; rakip kör)
		String istemci = c.computeOnClient(mc -> {
			SecimDurumPayload t = SecimEkrani.takim;
			int kilit = 0;
			for (SecimDurumPayload.Kart k : t.kulube()) if (k.durum() == SecimDurumPayload.Kart.KILITLI) kilit++;
			boolean kor = true;
			for (SecimDurumPayload.Satir r : t.rakipler()) kor &= r.sampiyon().isEmpty();
			return t.aram() + " " + t.kartlar().equals(benim) + " kilitli=" + kilit + " kor=" + kor + " bekleme=" + t.aramBekleme();
		});
		kontrol("istemci: ARAM paketi (kartlar, kilitli arkadaş kartı, kör rakip, bekleme)", istemci,
				istemci.startsWith("true true kilitli=") && !istemci.contains("kilitli=0") && istemci.contains("kor=true") && !istemci.endsWith("bekleme=0"));
		List<String> ekran = c.computeOnClient(mc -> SecimEkrani.gosterilenler(mc));
		kontrol("seçim ekranı yalnız kartları + kulübeyi gösterir", ekran, ekran.containsAll(benim) && ekran.size() <= benim.size() + 3);
		c.takeScreenshot("aram-secim");
		// Herkes seçti: gösterim 3 sn sonra biter (erken bitiş), son hazırlık başlar
		c.waitTicks(55);
		kontrol("herkes seçince 3 sn sonra son hazırlık", "", s.computeOnServer(sv -> AramSecimi.evre() == AramSecimi.Evre.SONLANDIRMA));
		if (arkadas != null) {
			String kilitli = s.computeOnServer(sv -> Mac.secimKontrol(oyuncu(sv), ChampionRegistry.get(arkadas)));
			kontrol("arkadaşın kartı kulübe kilidi (3 sn) dolmadan kapalı", kilitli, kilitli != null && kilitli.contains("aram.secim.kilitli"));
		}
		// 3 sn sonra kendi kartına geçiş; eski şampiyon kulübeye
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), ikinci));
		String gecis = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + AramSecimi.kulube("mavi").contains(ilk)
				+ " " + AramSecimi.kulube("mavi").contains(ikinci));
		kontrol("3 sn sonra kendi kartına geçti, eskisi kulübede", gecis, gecis.equals(ikinci + " true false"));
		if (arkadas != null) {
			c.waitTicks(65); // kulübe kilidi + yeni geçiş beklemesi
			s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), arkadas));
			String alindi = s.computeOnServer(sv -> oyuncu(sv).getAttached(Sampiyonlar.SECILI_SAMPIYON) + " " + AramSecimi.kulube("mavi").contains(ikinci));
			kontrol("son hazırlıkta arkadaşın kartı alındı, eskisi kulübede", alindi, alindi.equals(arkadas + " true"));
		}
	}

	@Override
	protected void oyun() {
		UUID u = s.computeOnServer(sv -> oyuncu(sv).getUUID());
		kontrol("maç başlayınca ARAM seçimi kapandı", "", s.computeOnServer(sv -> !AramSecimi.etkin() && !AramSecimi.secti(u)));
		s.runOnServer(Botlar::temizle);
	}
}
