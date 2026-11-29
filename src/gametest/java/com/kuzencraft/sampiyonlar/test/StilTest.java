package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.StilDenetimi;
import com.kuzencraft.sampiyonlar.client.efekt.StilCizici;
import com.kuzencraft.sampiyonlar.client.efekt.StilSahibi;
import com.kuzencraft.sampiyonlar.client.efekt.Stiller;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/**
 * Görsel stil kimlikleri (Ar-Ge 8 D4): {@code STIL_*} sabitleri şampiyon sınıflarında ({@link StilAraligi}), çizimleri
 * {@code client/efekt/stil/} altında; ortak liste yok. Ölçer: gerçek sınıflar kurala uyuyor, {@link StilDenetimi}
 * çakışan aralığı / aralık dışı sabiti / çift kimliği / notsuz sınıfı gerçekten yakalıyor, {@link GorselEfekt}'teki ortak
 * stiller 1-99'da, istemci kaydı ({@link Stiller}) her şampiyon stilini o şampiyonun çizicisine yolluyor.
 */
@Katman(Katman.HIZLI)
public class StilTest extends TestTabani {

	@StilAraligi(900000)
	static final class SahteA {
		public static final int STIL_SA_BIR = 900001, STIL_SA_IKI = 900002;
	}

	/** SahteA'nın aralığının içinden başlıyor. */
	@StilAraligi(900050)
	static final class SahteCakisan {
		public static final int STIL_SC_BIR = 900101;
	}

	@StilAraligi(901000)
	static final class SahteDisinda {
		public static final int STIL_SD_BIR = 901100;
	}

	@StilAraligi(902000)
	static final class SahteCift {
		public static final int STIL_SF_BIR = 902001, STIL_SF_YINE = 902001;
	}

	static final class SahteNotsuz {
		public static final int STIL_SN_BIR = 903001;
	}

	/** 1-99 ortak stillere ayrılmış. */
	@StilAraligi(value = 50, boyut = 10)
	static final class SahteOrtakta {
		public static final int STIL_SO_BIR = 51;
	}

	/** Fırtına Ayısı'nın aralığında kalmış ortak kimlik (STIL_KULE_KAPALI) başka sabite verilemez. */
	@StilAraligi(903100)
	static final class SahteTemiz {
		public static final int STIL_ST_BIR = 903101;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		// 1) Gerçek sınıflar
		List<Class<?>> gercek = new ArrayList<>();
		for (Champion s : ChampionRegistry.all()) gercek.add(s.getClass());
		String hata = dene(gercek.toArray(new Class<?>[0]));
		kontrol("şampiyon sınıfları kurala uyuyor", hata == null ? "tamam" : hata, hata == null);
		List<String> ortak = StilDenetimi.ortakSorunlari();
		kontrol("GorselEfekt'teki ortak stiller 1-" + StilDenetimi.ORTAK_SON + " arasında", ortak.isEmpty() ? "tamam" : ortak, ortak.isEmpty());

		// 2) Denetim bozuk durumu yakalıyor mu
		kontrol("temiz sahte sınıflar geçer", dene(SahteA.class, SahteTemiz.class), dene(SahteA.class, SahteTemiz.class) == null);
		yakalar("çakışan aralık", "çakışıyor", SahteA.class, SahteCakisan.class);
		yakalar("aralık dışı sabit", "dışında", SahteDisinda.class);
		yakalar("aynı kimlik iki sabitte", "iki sabitte", SahteCift.class);
		yakalar("@StilAraligi'siz sabit", "@StilAraligi yok", SahteNotsuz.class);
		yakalar("ortak aralıkta şampiyon", "geçersiz", SahteOrtakta.class);

		// 3) İstemci kaydı: her şampiyon stili kendi çizicisine gider
		int stil = 0, yanlis = 0, cizicisiz = 0;
		List<String> sorunlu = new ArrayList<>();
		for (Class<?> s : gercek) {
			Map<String, Integer> sabit = StilDenetimi.sabitler(s);
			stil += sabit.size();
			boolean cizicisiVar = false;
			for (Map.Entry<String, Integer> e : sabit.entrySet()) {
				StilCizici cz = Stiller.bul(e.getValue());
				if (cz == Stiller.ORTAK) continue;
				cizicisiVar = true;
				StilSahibi sahip = cz.getClass().getAnnotation(StilSahibi.class);
				if (sahip == null || !Arrays.asList(sahip.value()).contains(s)) {
					yanlis++;
					sorunlu.add(s.getSimpleName() + "." + e.getKey() + " → " + cz.getClass().getSimpleName());
				}
			}
			if (!sabit.isEmpty() && !cizicisiVar) {
				cizicisiz++;
				sorunlu.add(s.getSimpleName() + ": client/efekt/stil altında çizicisi yok");
			}
		}
		satir("şampiyon " + gercek.size() + ", stil sabiti " + stil + ", çizici " + Stiller.sayi());
		kontrol("stil sabiti var", stil, stil > 0);
		kontrol("yanlış çiziciye giden stil", yanlis == 0 ? "yok" : sorunlu, yanlis == 0);
		kontrol("çizicisi olmayan şampiyon", cizicisiz == 0 ? "yok" : sorunlu, cizicisiz == 0);
		kontrol("ortak stil ortak çizicide", Stiller.bul(GorselEfekt.STIL_OTOMATIK).getClass().getSimpleName(),
				Stiller.bul(GorselEfekt.STIL_OTOMATIK) == Stiller.ORTAK);
		kontrol("bilinmeyen stil ortak çizicide", Stiller.bul(987654321).getClass().getSimpleName(), Stiller.bul(987654321) == Stiller.ORTAK);
		bitir("Stil");
	}

	/** @return denetimin hata iletisi; geçtiyse null */
	private static String dene(Class<?>... siniflar) {
		try {
			StilDenetimi.denetle(List.of(siniflar));
			return null;
		} catch (IllegalStateException e) {
			return e.getMessage();
		}
	}

	private void yakalar(String ad, String beklenen, Class<?>... siniflar) {
		String hata = dene(siniflar);
		kontrol("denetim yakalar: " + ad, hata == null ? "yakalamadı" : hata, hata != null && hata.contains(beklenen));
	}
}
