package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.AtilmaEngeli;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.HataKalkani;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Olumsuzluk;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.champion.Zamanlayici;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.Runler;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 9 J1 (çökme ve ölüm): Kara Satır'ın Oyma pasifi statsız hedefte (kukla) hata vermiyor (Ç4); Ölüm Ateşi yanması
 * sürerken kaynağı şampiyonsuz kalınca sunucu düşmüyor, şampiyon bırakılınca süreli kayıtlar siliniyor (Ç1); yere bağlıyken
 * Gizemli Göç ve Sıçrama ışınlamıyor, bekleme harcamıyor (Ç9); <b>maçta</b> ölen (izleyici olan) şampiyon için
 * {@code Champion.oldu} çalışıyor (Kor Kız ölünce ayısı öfkelenip iyileşiyor, Ç2), ölenin kanalı, atılması ve gecikmeli işi
 * kesiliyor (Ç5), sisteki ölümsüz rakibin kimliği rakip istemciye gitmiyor (M6).
 */
@Katman(Katman.HIZLI)
public class CokmeOlumTest extends TestTabani {
	private static final String ATES_SAYFASI = "olum_atesi,mana_bandi,askinlik,firtina_toplama,zaman_tonigi,kozmik_icgoru,yetenek_hizi,adaptif,can_olcekli";
	static volatile boolean kanalBitti, kanalKesildi, vardi, isCalisti;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			oyma();
			olumAtesi();
			yereBagli();
			macOlumu();
		}
		bitir("Çökme/ölüm");
	}

	/** Ç4: Oyma (zırh kırma) şampiyon sayılan ama statı olmayan kuklada. */
	private void oyma() {
		hazirla("gece_avcisi");
		int k = kukla(0, 3);
		c.waitTicks(2);
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			EsyaPasifleri.guncelle(p, List.of("kara_satir"));
			String hata = null;
			float kayip = 0;
			try {
				for (int i = 0; i < 3; i++) kayip += Hasar.ver(p, kuklaVarlik(sv, k), 60, Hasar.Tur.FIZIKSEL, false);
			} catch (RuntimeException e) {
				hata = e.toString();
			}
			EsyaPasifleri.guncelle(p, List.of());
			return new Object[] {hata, kayip};
		});
		kontrol("C4 Oyma kuklada hata vermiyor", r[0] == null ? "yok" : r[0], r[0] == null);
		kontrol("C4 hasar isledi", (Float) r[1], (Float) r[1] > 0);
		temizle();
	}

	/** Ç1: Ölüm Ateşi yanması sürerken kaynak şampiyonsuz kalır. */
	private void olumAtesi() {
		hazirla("alev_lordu");
		String sayfa = s.computeOnServer(sv -> Runler.sec(oyuncu(sv), ATES_SAYFASI));
		kontrol("C1 olum atesi sayfasi secildi", sayfa == null ? "tamam" : sayfa, sayfa == null);
		int k = kukla(0, 4);
		c.waitTicks(3);
		s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, k), 40, Hasar.Tur.BUYU));
		c.waitTicks(3);
		int yanma = yanmaSayisi();
		kontrol("C1 yanma basladi", yanma, yanma == 1);
		float k1 = kayip(k);
		c.waitTicks(25);
		float k2 = kayip(k);
		kontrol("C1 yanma tik atiyor", k2 - k1, k2 > k1);

		// Çevrimiçi ama şampiyonsuz kaynak: seçim doğrudan silinir (sampiyonSec'in temizliği atlanır) → yalnız null denetimi korur
		int yakalanan = HataKalkani.yakalanan;
		int t0 = s.computeOnServer(MinecraftServer::getTickCount);
		s.runOnServer(sv -> oyuncu(sv).removeAttached(Sampiyonlar.SECILI_SAMPIYON));
		c.waitTicks(45);
		int t1 = s.computeOnServer(MinecraftServer::getTickCount);
		kontrol("C1 sampiyonsuz kaynakta sunucu suruyor", t1 - t0, t1 - t0 >= 40);
		kontrol("C1 hata kalkanina dusmedi (null denetimi)", HataKalkani.yakalanan - yakalanan, HataKalkani.yakalanan == yakalanan);
		kontrol("C1 yanma kaydi dustu", yanmaSayisi(), yanmaSayisi() == 0);

		// Şampiyonu bırakmak süreli rün kayıtlarını hemen siler
		hazirla("alev_lordu");
		s.runOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, k), 40, Hasar.Tur.BUYU));
		c.waitTicks(3);
		int once = yanmaSayisi();
		s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
		int sonra = yanmaSayisi();
		kontrol("C1 sampiyon birakilinca yanma silindi", sonra, once == 1 && sonra == 0);
		c.waitTicks(25);
		s.runOnServer(sv -> Runler.sec(oyuncu(sv), ""));
		temizle();
	}

	private int yanmaSayisi() {
		return s.computeOnServer(sv -> {
			try {
				var f = Runler.class.getDeclaredField("YANMALAR");
				f.setAccessible(true);
				return ((List<?>) f.get(null)).size();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	/** Ç9: yere bağlıyken ışınlanma yok, yetenek/büyü harcanmıyor; serbest kalınca çalışıyor. */
	private void yereBagli() {
		hazirla("kasif");
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			if (!"sicrama".equals(SihirdarBuyuleri.secili(p)[0])) SihirdarBuyuleri.sec(p, 0, "sicrama");
			SihirdarBuyuleri.beklemeSifirla(p);
			Vec3 once = p.position();
			AtilmaEngeli.yereBagla(p, 200);
			Vec3 a = Hareket.isinlanDuvarAsar(p, new Vec3(0, 0, 1), 5);
			Vec3 b = Hareket.isinlan(p, new Vec3(0, 0, 1), 5);
			AbilityManager.useAbility(p, new YetenekKullanPayload(2, 0, 0)); // Gizemli Göç
			int bekleme = AbilityManager.durum(p).sayaclar[2];
			SihirdarBuyuleri.kullan(p, 0);
			return new Object[] {a == null && b == null, bekleme, p.position().distanceTo(once)};
		});
		kontrol("C9 yere bagliyken isinlan null doner", (Boolean) r[0] ? 1 : 0, (boolean) (Boolean) r[0]);
		kontrol("C9 yere bagliyken Gizemli Goc beklemesi baslamadi", (Integer) r[1], (Integer) r[1] == 0);
		kontrol("C9 yere bagliyken konum degismedi", (Double) r[2], (Double) r[2] < 0.1);
		Object[] q = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			AtilmaEngeli.hepsiniTemizle();
			Vec3 once = p.position();
			AbilityManager.useAbility(p, new YetenekKullanPayload(2, 0, 0));
			double goc = p.position().distanceTo(once);
			Vec3 ara = p.position();
			SihirdarBuyuleri.kullan(p, 0); // bekleme harcanmış olsaydı "hazır değil" derdi
			return new Object[] {AbilityManager.durum(p).sayaclar[2], goc, p.position().distanceTo(ara)};
		});
		kontrol("C9 serbestken Gizemli Goc calisiyor", (Double) q[1], (Integer) q[0] > 0 && (Double) q[1] > 1);
		kontrol("C9 serbestken Sicrama calisiyor (bekleme harcanmamis)", (Double) q[2], (Double) q[2] > 1);
		s.runOnServer(sv -> SihirdarBuyuleri.beklemeSifirla(oyuncu(sv)));
		c.waitTicks(5);
	}

	/** Ç2 + Ç5 + M6: tek oyunculu maçta Kor Kız ölür. */
	private void macOlumu() {
		Minyonlar.dalgalarKapali = true;
		Dukkan.pasifAltinKapali = true;
		kanalBitti = kanalKesildi = vardi = isCalisti = false;
		s.runOnServer(sv -> {
			VadiNoktalari n = new VadiNoktalari();
			n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
			n.kirmizi = new VadiNoktalari.Us(40.5, -60, 40.5, 180);
			VadiNoktalari.kaydet(sv, n);
		});
		s.runCommand("execute as @p run vadi katil mavi");
		s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kor_kiz"));
		String hata = s.computeOnServer(Mac::baslat);
		kontrol("mac baslat", hata == null ? "tamam" : hata, hata == null);
		c.waitTicks(5);
		s.runOnServer(sv -> {
			ModNetworking.sec(oyuncu(sv), "kor_kiz");
			Mac.istatistik(oyuncu(sv)).kilitli = true;
			Mac.secimSayaci(2);
		});
		c.waitTicks(10);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		kontrol("oyun basladi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.OYUN);

		// Ayıyı çağır (maç 1. seviyede başlar: ulti derecesi elle)
		s.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 50");
		c.waitTicks(3);
		s.runOnServer(sv -> {
			Statlar st = st(sv);
			st.derece[3] = 1;
			st.mana = st.maxMana();
			AbilityManager.sayaclariSifirla(oyuncu(sv));
		});
		yetenek(3);
		int ayiGeldi = bekle(60, sv -> ayi(sv) != null);
		kontrol("ayi cagrildi", ayiGeldi, ayiGeldi >= 0);
		if (ayiGeldi < 0) return;
		s.runOnServer(sv -> ayi(sv).setHealth(ayi(sv).getMaxHealth() * 0.5F));

		sisSuzgeci();

		// Ç5: süren kanal, atılma ve gecikmeli iş
		s.runOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Kanal.baslat(p, 400, false, null, () -> kanalBitti = true, () -> kanalKesildi = true);
			Hareket.atil(p, p.position().add(30, 0, 0), 0.05, 400, e -> vardi = true, null);
			Zamanlayici.sonra(p, 300, () -> isCalisti = true);
		});
		c.waitTicks(3);
		boolean suruyor = s.computeOnServer(sv -> Kanal.aktif(oyuncu(sv)) && Hareket.atiliyorMu(oyuncu(sv)) && Zamanlayici.bekleyen(oyuncu(sv)) == 1);
		kontrol("C5 olmeden once kanal/atilma/is suruyor", suruyor ? 1 : 0, suruyor);

		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			float ayiOnce = ayi(sv).getHealth();
			p.damageCooldownTime = 0;
			p.hurtServer((ServerLevel) p.level(), p.damageSources().generic(), 100_000);
			Yoldas a = ayi(sv);
			return new Object[] {p.isSpectator(), Mac.istatistik(p).olum, a != null && a.ofkeli(), a == null ? 0F : a.getHealth() - ayiOnce,
					Kanal.aktif(p), Hareket.atiliyorMu(p), Zamanlayici.bekleyen(p)};
		});
		kontrol("macta oldu: izleyici, olum sayildi", (Integer) r[1], (Boolean) r[0] && (Integer) r[1] == 1);
		kontrol("C2 macta Champion.oldu calisti: ayi ofkeli", (Boolean) r[2] ? 1 : 0, (boolean) (Boolean) r[2]);
		kontrol("C2 ayi eksik caninin yarisini doldurdu", (Float) r[3], (Float) r[3] > 1);
		kontrol("C5 olunce kanal kesildi", (Boolean) r[4] ? 1 : 0, !(Boolean) r[4] && kanalKesildi && !kanalBitti);
		kontrol("C5 olunce atilma durdu", (Boolean) r[5] ? 1 : 0, !(Boolean) r[5]);
		kontrol("C5 olunce bekleyen is silindi", (Integer) r[6], (Integer) r[6] == 0);
		c.waitTicks(20);
		kontrol("C5 oluyken geri cagrilar calismadi", 0, !kanalBitti && !vardi && !isCalisti);

		s.runOnServer(sv -> Mac.bitir(sv, "mavi"));
		c.waitTicks(2);
		c.runOnClient(mc -> mc.gui.setScreen(null));
		for (int i = 0; i < 30 && Mac.asama() != Mac.Asama.BEKLEME; i++) c.waitTicks(10);
		kontrol("mac sifirlandi", Mac.asama().ordinal(), Mac.asama() == Mac.Asama.BEKLEME);
	}

	/** M6: sisteki (uzak) ölümsüz rakip oyuncuya giden listede yok, görünen (yakın) var. */
	private void sisSuzgeci() {
		int[] id = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			ServerLevel l = (ServerLevel) p.level();
			return new int[] {Kukla.koy(l, p.position().add(0, 0, 4), 180, Takimlar.KIRMIZI, false).getId(),
					Kukla.koy(l, p.position().add(45, 0, 0), 180, Takimlar.KIRMIZI, false).getId()};
		});
		c.waitTicks(15); // sis 5 tick'te bir hesaplanır
		Object[] r = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			Entity yakin = p.level().getEntity(id[0]), uzak = p.level().getEntity(id[1]);
			if (!(yakin instanceof LivingEntity y) || !(uzak instanceof LivingEntity u)) return null;
			Olumsuzluk.ver(y, 400);
			Olumsuzluk.ver(u, 400);
			List<Integer> hepsi = Olumsuzluk.gorunenler(sv), oyuncuya = Olumsuzluk.gorunenler(sv, p);
			return new Object[] {Sis.aktif() && Sis.istemcidenGizle(p, u) && !Sis.istemcidenGizle(p, y), hepsi.contains(id[0]) && hepsi.contains(id[1]),
					oyuncuya.contains(id[0]), oyuncuya.contains(id[1])};
		});
		if (r == null) {
			kontrol("M6 kuklalar kuruldu", 0, false);
			return;
		}
		kontrol("M6 suzulmemis liste ikisini de iceriyor", (Boolean) r[1] ? 1 : 0, (boolean) (Boolean) r[1]);
		kontrol("M6 gorunen olumsuz oyuncuya gidiyor", (Boolean) r[2] ? 1 : 0, (boolean) (Boolean) r[2]);
		if ((Boolean) r[0]) {
			kontrol("M6 sisteki olumsuz oyuncuya gitmiyor", (Boolean) r[3] ? 1 : 0, !(Boolean) r[3]);
		} else {
			satir("M6 ATLANDI: bu kurulumda uzak kukla sisle gizlenmedi (sis etkin degil ya da menzilde); suzgec olculemedi");
		}
		s.runOnServer(sv -> {
			Olumsuzluk.hepsiniTemizle();
			Kukla.temizle(sv);
		});
		c.waitTicks(2);
	}

	private static Yoldas ayi(MinecraftServer sv) {
		for (ServerLevel l : sv.getAllLevels()) {
			for (Entity e : l.getAllEntities()) {
				if (e instanceof Yoldas y && y.isAlive()) return y;
			}
		}
		return null;
	}
}
