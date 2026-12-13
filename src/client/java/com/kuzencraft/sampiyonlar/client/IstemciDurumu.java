package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.client.efekt.CanCubugu;
import com.kuzencraft.sampiyonlar.client.efekt.EfektMotoru;
import com.kuzencraft.sampiyonlar.client.efekt.KuleGorseli;
import com.kuzencraft.sampiyonlar.network.BuyuDurumPayload;
import com.kuzencraft.sampiyonlar.network.DurumPayload;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.network.RunDurumPayload;
import com.kuzencraft.sampiyonlar.network.SecimDurumPayload;
import com.kuzencraft.sampiyonlar.network.StatPayload;
import com.kuzencraft.sampiyonlar.network.TabloPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/**
 * İstemcide sunucudan gelen bütün geçici durumu (HUD'lar, çubuklar, sis, önbellekler, nişan) tek yerde sıfırlar. Bağlantı
 * kesilince <b>ve</b> yeni bağlantıda (JOIN) çağrılır: eskiden yalnız bir kısmı DISCONNECT'te sıfırlanıyordu; geri çağırma
 * çubuğu, teslim oylaması, can çubuğu renkleri (varlık kimliği → başka dünyada başka varlık) başka dünyada asılı kalıyordu
 * (H5; 0.47.0'da Sesler/Sis'te düzeltilen hatanın aynısı).
 * <p>Sunucudan gelen yeni bir istemci durumu eklersen buraya da ekle. Kullanıcı tercihleri (atış modu, menzil halkası) kalır.
 */
public final class IstemciDurumu {
	/** Testler için: kaç kez sıfırlandı. */
	public static volatile int sayac;

	private IstemciDurumu() {}

	static void init() {
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> sifirla());
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sifirla());
	}

	public static void sifirla() {
		sayac++;
		// Maç / şampiyon / envanter durumu
		SampiyonlarClient.durum = DurumPayload.BOS;
		SampiyonlarClient.stat = StatPayload.BOS;
		SampiyonlarClient.tuslariSifirla();
		com.kuzencraft.sampiyonlar.client.efekt.CubukNisani.sifirla(); // nişangâhın altındaki baş üstü bloğu
		MacHud.durum = MacPayload.BOS;
		// Maç eşya durumu da: kalırsa başka dünyada E envanteri kapalı ve 5-0 eşya tuşları maçtaymış gibi kalıyordu
		EsyaHud.durum = EnvanterPayload.BOS;
		TabEkrani.tablo = TabloPayload.BOS;
		TabEkrani.ek = com.kuzencraft.sampiyonlar.network.TabEkPayload.BOS; // Tab ekleri (Ar-Ge 23 A10)
		TabEkrani.sifirla();
		ObjektifHud.durum = com.kuzencraft.sampiyonlar.network.ObjektifPayload.BOS;
		SecimEkrani.takim = SecimDurumPayload.BOS;
		LobiEkrani.sifirla();
		BuyuHud.durum = BuyuDurumPayload.BOS;
		BuyuSecimEkrani.mod = "klasik"; // büyü seçiminin modu (Ar-Ge 26 aşama 4d)
		modUygula("klasik", net.minecraft.client.Minecraft.getInstance().hasSingleplayerServer()); // ARAM veri katmanı
		RunHud.durum = RunDurumPayload.BOS;
		com.kuzencraft.sampiyonlar.champion.Donusum.istemciAyarla(null); // dönüşümlü şampiyonun formu (Parti 21)
		EvrimHud.sifirla(); // yetenek evrimi (Parti 20)
		OduncHud.sifirla(); // ödünç kit (Parti 24)
		RunSayfaIstemci.sifirla(); // son rün sayfası işleminin sonucu
		MacSonuEkrani.birak(true);
		DukkanEkrani.sifirla(); // son sunucu mesajı
		AntrenmanEkrani.sifirla(); // antrenman aracı durumu (B14)
		GeribildirimEkrani.sifirla(); // taslak, hedef satırı, açık pencere
		SurumIstemci.sifirla();
		TusKalkani.sifirla(); // Vadi kalkanı tuş katmanının sunucu ayarı
		com.kuzencraft.sampiyonlar.client.kalip.KalipModu.kapat(); // Vadi yerleştirme kalıbı (önizleme)
		VadiGunduzu.sifirla(); // Vadi alanında gündüz görünümü
		// Zamanlı çubuklar ve uyarılar (bitiş = oyun zamanı + kalan: başka dünyada asılı kalıyordu)
		GeriCagirHud.sifirla();
		TeslimHud.sifirla();
		KuleUyari.sifirla();
		CephaneHud.sifirla(); // mermi göstergesi, yenileme sayacı, sol tık yuvası
		KendiDurumHud.sifirla(); // hasar parlaması, yön yayları, KK parlaması (Ar-Ge 27 C)
		OlumOzetiHud.sifirla();
		DuyuruHud.sifirla();
		VurusHissi.sifirla();
		PingIstemci.temizle();
		MinimapHud.sifirla();
		com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.istemciAyarla(null); // sunucunun alan paketi yeniden gelir
		EsyaIkonu.unut(); // doku önbelleği (kaynak paketi değişmiş olabilir)
		// Varlık kimliğine bağlı önbellekler (kimlikler başka dünyada başka varlıklara ait)
		Gorus.sifirla();
		EfektDurumu.temizle();
		com.kuzencraft.sampiyonlar.client.model.anim.AnimasyonDurumu.sifirla(); // oynayan 3B model klipleri
		EfektMotoru.temizle();
		KuleGorseli.sifirla();
		CanCubugu.sifirla();
		com.kuzencraft.sampiyonlar.client.efekt.Gorunum.sifirla(); // Ar-Ge 23: halkalar, KK, kalkan, sabır, görüldün
		com.kuzencraft.sampiyonlar.client.efekt.SonVurusGostergesi.sifirla(); // son vuruş göstergesi
		IstatistikHud.sifirla(); // istatistik kutusu + incelenen birim
		EtkiHud.sifirla(); // güçlendirme/zayıflatma çubuğu (Ar-Ge 23)
		IzleyiciHud.sifirla(); // izleyici yayın şeridi (Ar-Ge 23 A15)
	}

	/**
	 * Sunucunun maç modunu ({@code MacModuPayload}) istemcinin LoL verisine uygular: ayrılmış sunucuya bağlı istemcide
	 * {@code lol/aram.json → katman} (dükkân, ipucu, eşya listesi ARAM sayılarıyla) kurulur ya da kalkar. Tek oyunculu /
	 * tümleşik sunucuda istemci ile sunucu aynı {@code LolVeri}'yi paylaşır: orada sunucu kurar, istemci dokunmaz.
	 */
	public static void modUygula(String mod, boolean tekOyunculu) {
		if (tekOyunculu) return;
		com.kuzencraft.sampiyonlar.mac.MacModu m = com.kuzencraft.sampiyonlar.mac.MacModu.bul(mod);
		if (m != com.kuzencraft.sampiyonlar.mac.MacModu.etkin()) com.kuzencraft.sampiyonlar.mac.MacModu.ayarla(m);
	}
}
