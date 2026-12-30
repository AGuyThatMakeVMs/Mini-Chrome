import com.thedarkone.minichrome.*;
import java.util.*;

/** Benchmark simples (JVM pura) para comparar otimizações entre versões. */
public class Bench {
    static long time(Runnable r, int warm, int iters) {
        for (int i = 0; i < warm; i++) r.run();
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < iters; i++) r.run();
            long dt = System.nanoTime() - t0;
            if (dt < best) best = dt;
        }
        return best;
    }
    static String ms(long ns, int iters) {
        return String.format(Locale.US, "%.3f ms total, %.1f ns/op (%d op)", ns / 1e6, (double) ns / iters, iters);
    }
    static void run(String name, Runnable r, int warm, int iters) {
        System.out.println(String.format("%-26s: %s", name, ms(time(r, warm, iters), iters)));
    }
    static List<Downloads.Entry> sampleDownloads(int n) {
        List<Downloads.Entry> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Downloads.Entry e = new Downloads.Entry(1000 + i, "arquivo_foto_video_" + i + ".jpg",
                "https://exemplo.com/arquivos/download/" + i + "/arquivo_foto_video_" + i + ".jpg?token=abc" + i,
                "image/jpeg", 1767000000000L + i * 1000L);
            e.total = 5_000_000 + i; e.done = (i % 3 == 0) ? e.total : 1_200_000; e.status = (i % 3 == 0) ? 1 : 0;
            list.add(e);
        }
        return list;
    }
    static List<String> sampleHistory() {
        List<String> h = new ArrayList<>();
        for (int i = 0; i < 30; i++) h.add("pesquisa anterior " + i + " mini chrome");
        return h;
    }
    public static void main(String[] a) throws Exception {
        final BrowserGeometry geo = new BrowserGeometry();
        geo.setScreen(1080, 2400, 80, 40); geo.placeDefault();
        final int[] k = {0};
        run("geo.refit", () -> {
            k[0]++;
            if ((k[0] & 1) == 0) geo.refit(1080, 2400, 80, 40); else geo.refit(720, 1600, 24, 0);
        }, 2000, 20000);

        final List<Downloads.Entry> list60 = sampleDownloads(60);
        final String json60 = Downloads.toJson(list60);
        run("downloads.toJson(60)", () -> Downloads.toJson(list60), 500, 5000);
        System.out.println("  [json length: " + json60.length() + " chars]");
        run("downloads.fromJson(60)", () -> Downloads.fromJson(json60), 500, 5000);
        run("downloads.refresh(60)", () -> Downloads.fromJson(Downloads.toJson(list60)), 500, 5000);

        final List<String> hist = sampleHistory();
        run("suggest.filterHistory(30)", () -> Suggestions.filterHistory(hist, "mini"), 1000, 20000);
        run("suggest.pushHistory(30)", () -> Suggestions.pushHistory(hist, "teste novo"), 1000, 20000);
        final String sug = "[\"mini\",[\"mini chrome\",\"mini chrome download\",\"mini chrome apk\",\"mini game\",\"mini\",\"minicraft\",\"minecraft\",\"minimal\",\"mini browser\",\"mini chrome pc\"]]";
        run("suggest.parseSuggest", () -> Suggestions.parseSuggest(sug), 1000, 20000);
        run("suggest.merge", () -> Suggestions.merge(hist, Suggestions.parseSuggest(sug)), 1000, 20000);

        final String flat = "{\"id\":\"123\",\"name\":\"foto.png\",\"url\":\"https://exemplo.com/a\",\"mime\":\"image/png\",\"total\":\"5000\",\"done\":\"1200\",\"time\":\"1767000000000\",\"status\":\"0\"}";
        run("minijson.parseFlatObject", () -> MiniJson.parseFlatObject(flat), 1000, 20000);

        // custo de criar uma Thread por consulta vs reutilizar um executor
        final int N = 200;
        Runnable noop = () -> {};
        run("thread.new x" + N, () -> {
            for (int i = 0; i < N; i++) {
                Thread t = new Thread(noop); t.setDaemon(true); t.start();
                try { t.join(); } catch (InterruptedException ignored) {}
            }
        }, 2, 5);
        final java.util.concurrent.ExecutorService ex = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "bench"); t.setDaemon(true); return t; });
        run("executor.submit x" + N, () -> {
            for (int i = 0; i < N; i++) {
                try { ex.submit(noop).get(); } catch (Exception ignored) {}
            }
        }, 2, 5);
        ex.shutdownNow();
    }
}
