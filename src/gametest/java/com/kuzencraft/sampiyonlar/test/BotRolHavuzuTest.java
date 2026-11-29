package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Roller;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Botların rol havuzu (kullanıcı, 21 Kasım 2026: "botlarla oynadığımda her el aynı şampiyonlar geliyor"): her şampiyonun
 * json {@code "roller"}'ı LoL pozisyonlarından (en az bir, geçerli rol kimliği, tekrarsız), her rolün havuzunda en az 3
 * şampiyon; bir rolde 20 rastgele çekişte en az 3 farklı şampiyon; alınmış/yasaklı şampiyon gelmez; ana rol ağırlığı yan
 * rolden büyük; art arda maçlarda ({@link Botlar#gecmiseYaz}) aynı şampiyon nadiren tekrar gelir; geçmiş sıfırlama
 * defterinde kayıtlı.
 */
@Katman(Katman.HIZLI)
public class BotRolHavuzuTest extends TestTabani {
	private static final String[] ROLLER = {"ust", "orman", "orta", "alt", "destek"};

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runOnServer(sv -> Botlar.gecmisiSil());

			String hatali = s.computeOnServer(sv -> {
				StringBuilder sb = new StringBuilder();
				for (Champion ch : ChampionRegistry.all()) {
					List<String> r = ch.roller();
					boolean gecerli = !r.isEmpty() && new HashSet<>(r).size() == r.size() && r.stream().allMatch(x -> Roller.bul(x) != null);
					boolean jsonda = ch.lol() != null && !ch.lol().roller().isEmpty();
					if (!gecerli || !jsonda) sb.append(ch.id()).append(r).append(' ');
				}
				return sb.toString().trim();
			});
			kontrol("her şampiyonun json'da en az bir geçerli rolü var", hatali.isEmpty() ? "hepsi" : hatali, hatali.isEmpty());

			for (String rol : ROLLER) {
				int n = s.computeOnServer(sv -> (int) ChampionRegistry.all().stream().filter(ch -> Botlar.rolUyar(ch, rol)).count());
				kontrol("havuz " + rol + " >= 3", n, n >= 3);
			}

			for (String rol : ROLLER) {
				int farkli = s.computeOnServer(sv -> {
					Set<String> l = new HashSet<>();
					for (int i = 0; i < 20; i++) {
						Champion ch = Botlar.rastgeleSampiyon(Takimlar.MAVI, List.of(), rol, Set.of());
						if (!Botlar.rolUyar(ch, rol)) return -1;
						l.add(ch.id());
					}
					return l.size();
				});
				kontrol("20 çekiş " + rol + ": rolüne uygun, en az 3 farklı", farkli, farkli >= 3);
			}

			// Havuzdan biri dışında hepsi alınmış/yasaklı: kalan gelir
			String kalan = s.computeOnServer(sv -> {
				List<Champion> havuz = new ArrayList<>(ChampionRegistry.all().stream().filter(ch -> Botlar.rolUyar(ch, "orta")).toList());
				Champion son = havuz.removeLast();
				Set<String> haric = new HashSet<>();
				for (Champion ch : havuz) haric.add(ch.id());
				for (int i = 0; i < 10; i++) if (Botlar.rastgeleSampiyon(Takimlar.MAVI, List.of(), "orta", haric) != son) return "yanlis";
				return son.id();
			});
			kontrol("alınmış/yasaklı şampiyon gelmez", kalan, !kalan.equals("yanlis"));

			// Ana rol ağırlığı yan rolden büyük (ör. Rüzgar Kılıcı: orta ana, üst yan)
			double[] ag = s.computeOnServer(sv -> new double[] {
					Botlar.agirlik(ChampionRegistry.get("ruzgar_kilici"), Takimlar.MAVI, "orta"),
					Botlar.agirlik(ChampionRegistry.get("ruzgar_kilici"), Takimlar.MAVI, "ust")});
			kontrol("ana rol ağırlığı > yan rol", ag[0] - ag[1], ag[0] > ag[1]);

			// Art arda 30 maç × 5 rol: önceki maçın şampiyonu nadiren tekrar (eskiden bot hep aynısını kilitliyordu)
			int tekrar = s.computeOnServer(sv -> {
				Botlar.gecmisiSil();
				int t = 0;
				for (String rol : ROLLER) {
					String onceki = null;
					for (int mac = 0; mac < 30; mac++) {
						String id = Botlar.rastgeleSampiyon(Takimlar.MAVI, List.of(), rol, Set.of()).id();
						if (id.equals(onceki)) t++;
						Botlar.gecmiseYaz(Takimlar.MAVI, rol, id);
						onceki = id;
					}
				}
				return t;
			});
			kontrol("150 maçta art arda aynı şampiyon <= 10", tekrar, tekrar <= 10);

			double gecmisli = s.computeOnServer(sv -> {
				Botlar.gecmisiSil();
				Botlar.gecmiseYaz(Takimlar.MAVI, "orta", "tilki_buyucu");
				double a = Botlar.agirlik(ChampionRegistry.get("tilki_buyucu"), Takimlar.MAVI, "orta")
						/ Botlar.agirlik(ChampionRegistry.get("tilki_buyucu"), Takimlar.KIRMIZI, "orta");
				Botlar.gecmisiSil();
				return a;
			});
			kontrol("son maçta oynanan şampiyonun ağırlığı düşer (yalnız o takım + rolde)", gecmisli, gecmisli < 0.5);

			boolean kayitli = MacDurumu.kayitlar().contains("BotSecimGecmisi");
			kontrol("geçmiş sıfırlama defterinde", kayitli, kayitli);
		}
		bitir("BotRolHavuzu");
	}
}
