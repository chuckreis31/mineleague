package com.kuzencraft.sampiyonlar.test;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Roller;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Botların sihirdar büyü çifti ({@code botlar.json → buyuSecimi}, Ar-Ge 18 G): her rolün çifti geçerli (iki farklı, seçilebilir
 * büyü, ilki Sıçrama), Orman Çarpma alır, rol başına Tutuştur'a kilitlenmemiş (en az 3 farklı çift), şampiyon istisnaları
 * gerçek şampiyon/geçerli büyü, istisna rolde işler, bilinmeyen rol/şampiyon için null/rol yedeği.
 */
@Katman(Katman.HIZLI)
public class BotBuyuTest extends TestTabani {
	private static final String[] ROLLER = {"ust", "orman", "orta", "alt", "destek"};

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			String kotu = s.computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (String rol : ROLLER) {
					String[] k = Botlar.buyuCifti(null, rol);
					boolean ok = k != null && !k[0].equals(k[1]) && SihirdarBuyuleri.secilebilir(k[0]) && SihirdarBuyuleri.secilebilir(k[1]) && k[0].equals("sicrama");
					if (!ok) sb.append(rol).append(' ');
				}
				return sb.toString().trim();
			});
			kontrol("her rolün çifti geçerli (Sıçrama + başka)", kotu.isEmpty() ? "hepsi" : kotu, kotu.isEmpty());

			String orman = s.computeOnServer(sv -> String.join(",", Botlar.buyuCifti(null, "orman")));
			kontrol("Orman: Sıçrama + Çarpma", orman, orman.equals("sicrama,carpma"));

			int farkli = s.computeOnServer(sv -> {
				java.util.Set<String> l = new java.util.HashSet<>();
				for (String rol : ROLLER) l.add(String.join(",", Botlar.buyuCifti(null, rol)));
				return l.size();
			});
			kontrol("roller aynı çifte kilitli değil (>= 3 farklı)", farkli, farkli >= 3);

			String ist = s.computeOnServer(sv -> {
				JsonObject o = Botlar.veriTest().getAsJsonObject("buyuSecimi").getAsJsonObject("sampiyon");
				StringBuilder sb = new StringBuilder();
				for (String id : o.keySet()) {
					if (ChampionRegistry.get(id) == null) sb.append(id).append("(yok) ");
					for (String rol : o.getAsJsonObject(id).keySet()) {
						if (!rol.equals("hepsi") && Roller.bul(rol) == null) sb.append(id).append('/').append(rol).append("(rol) ");
						String[] k = Botlar.buyuCifti(id, rol.equals("hepsi") ? "ust" : rol);
						var a = o.getAsJsonObject(id).getAsJsonArray(rol);
						if (k == null || !k[0].equals(a.get(0).getAsString()) || !k[1].equals(a.get(1).getAsString())) sb.append(id).append('/').append(rol).append("(cift) ");
					}
				}
				return sb.toString().trim();
			});
			kontrol("şampiyon istisnaları gerçek şampiyon, geçerli rol/büyü", ist.isEmpty() ? "hepsi" : ist, ist.isEmpty());

			String[] oz = s.computeOnServer(sv -> new String[] {String.join(",", Botlar.buyuCifti("isik_buyucusu", "destek")),
					String.join(",", Botlar.buyuCifti("isik_buyucusu", "orta")), String.join(",", Botlar.buyuCifti("yok_boyle", "alt"))});
			kontrol("Işık Büyücüsü destekte Şifa", oz[0], oz[0].equals("sicrama,iyilestirme"));
			kontrol("Işık Büyücüsü ortada rol varsayılanı", oz[1], oz[1].equals("sicrama,tutusturma"));
			kontrol("bilinmeyen şampiyon rol varsayılanı", oz[2], oz[2].equals("sicrama,iyilestirme"));
		}
		bitir("BotBuyu");
	}
}
