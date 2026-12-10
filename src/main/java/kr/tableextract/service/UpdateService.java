package kr.tableextract.service;

import kr.tableextract.config.Settings;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

/**
 * 새 버전 확인/내려받기/적용. GitHub 릴리스(공개 저장소)의 최신 릴리스를 조회한다.
 * 릴리스 규칙: 태그 vX.Y.Z, 첨부 table_extract_vX.Y.Z.zip (+ 같은 이름의 .sha256 또는 GitHub digest).
 * 토큰은 쓰지 않는다(공개 저장소의 읽기 전용 조회).
 */
public final class UpdateService {
    public static final String REPO = "z0104241/hwp-table-extract";
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases/latest";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String DOWNLOAD_PREFIX = "https://github.com/" + REPO + "/releases/download/";

    /** zipUrl/sha256 이 비어 있으면 자동 적용 불가 → 릴리스 페이지만 연다. */
    public record Release(String tag, String version, String notes, String pageUrl, String zipUrl, String zipName, long zipSize, String sha256) {
        public boolean autoApplicable() { return !zipUrl.isEmpty() && !sha256.isEmpty(); }
    }

    private UpdateService() { }

    // ------------------------------------------------------------------ 조회

    /** 최신 릴리스. 릴리스가 아직 없으면 null. 네트워크 오류는 IOException. */
    public static Release fetchLatest() throws IOException, InterruptedException {
        String body = get(API, "application/vnd.github+json");
        if (body == null) return null;
        return parse(body, UpdateService::fetchText);
    }

    interface TextFetcher { String fetch(String url) throws IOException, InterruptedException; }

    /** 테스트 가능하도록 분리. sha256 첨부 파일을 읽을 때만 fetcher 를 쓴다. */
    static Release parse(String json, TextFetcher fetcher) throws IOException, InterruptedException {
        Map<String, Object> o = MiniJson.obj(MiniJson.parse(json));
        String tag = MiniJson.str(o.get("tag_name"));
        if (tag.isEmpty() || Boolean.TRUE.equals(o.get("draft")) || Boolean.TRUE.equals(o.get("prerelease"))) return null;
        String ver = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
        String zipUrl = "", zipName = "", sha = "";
        long size = 0;
        List<Object> assets = MiniJson.arr(o.get("assets"));
        for (Object a : assets) {
            Map<String, Object> m = MiniJson.obj(a);
            String name = MiniJson.str(m.get("name"));
            String url = MiniJson.str(m.get("browser_download_url"));
            if (name.toLowerCase(Locale.ROOT).endsWith(".zip") && url.startsWith(DOWNLOAD_PREFIX)) {
                zipUrl = url; zipName = name;
                size = m.get("size") instanceof Double d ? d.longValue() : 0;
                String dg = MiniJson.str(m.get("digest"));
                if (dg.startsWith("sha256:")) sha = dg.substring(7).toLowerCase(Locale.ROOT);
                break;
            }
        }
        if (!zipUrl.isEmpty() && sha.isEmpty()) {
            for (Object a : assets) {
                Map<String, Object> m = MiniJson.obj(a);
                String url = MiniJson.str(m.get("browser_download_url"));
                if (MiniJson.str(m.get("name")).equals(zipName + ".sha256") && url.startsWith(DOWNLOAD_PREFIX)) {
                    String t = fetcher.fetch(url);
                    if (t != null) {
                        String h = t.trim().split("\\s+")[0].toLowerCase(Locale.ROOT);
                        if (h.matches("[0-9a-f]{64}")) sha = h;
                    }
                }
            }
        }
        String page = MiniJson.str(o.get("html_url"));
        if (!page.startsWith("https://github.com/" + REPO + "/")) page = RELEASES_PAGE;
        return new Release(tag, ver, MiniJson.str(o.get("body")).trim(), page, zipUrl, zipName, size, sha);
    }

    /** 숫자 마디 비교: remote 가 local 보다 높으면 true. local 이 "dev" 같은 비숫자면 false. */
    public static boolean isNewer(String remote, String local) {
        int[] r = nums(remote), l = nums(local);
        if (r == null || l == null) return false;
        for (int i = 0; i < Math.max(r.length, l.length); i++) {
            int a = i < r.length ? r[i] : 0, b = i < l.length ? l[i] : 0;
            if (a != b) return a > b;
        }
        return false;
    }

    private static int[] nums(String v) {
        if (v == null || !v.matches("\\d+(\\.\\d+)*")) return null;
        String[] p = v.split("\\.");
        int[] n = new int[p.length];
        for (int i = 0; i < p.length; i++) {
            try { n[i] = Integer.parseInt(p[i]); } catch (NumberFormatException e) { return null; }
        }
        return n;
    }

    // ------------------------------------------------------------------ 네트워크

    private static HttpClient client() {
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
    }

    private static HttpRequest.Builder req(String url, String accept) {
        // User-Agent 는 일반적인 앱 이름만 쓴다(개인 정보 없음).
        return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                .header("Accept", accept).header("User-Agent", "hwp-table-extract-updater");
    }

    /** 404 → null. 그 외 오류는 IOException. */
    private static String get(String url, String accept) throws IOException, InterruptedException {
        HttpResponse<String> r = client().send(req(url, accept).GET().build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (r.statusCode() == 404) return null;
        if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
        return r.body();
    }

    private static String fetchText(String url) throws IOException, InterruptedException { return get(url, "*/*"); }

    /** zip 을 앱 데이터 폴더의 update/ 로 내려받고 SHA-256 을 검증한다. 취소하면 null. */
    public static Path download(Release r, LongConsumer progress, BooleanSupplier cancelled) throws IOException, InterruptedException {
        if (!r.autoApplicable()) throw new IOException("자동 업데이트 정보가 릴리스에 없습니다");
        if (!r.zipUrl().startsWith(DOWNLOAD_PREFIX)) throw new IOException("허용되지 않은 다운로드 주소");
        Path dir = updateDir();
        Files.createDirectories(dir);
        Path part = dir.resolve(r.zipName() + ".part");
        Path zip = dir.resolve(r.zipName());
        HttpResponse<InputStream> resp = client().send(req(r.zipUrl(), "application/octet-stream").GET().build(), HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() != 200) throw new IOException("HTTP " + resp.statusCode());
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); } catch (Exception e) { throw new IOException(e); }
        long total = 0;
        try (InputStream in = resp.body(); OutputStream out = Files.newOutputStream(part)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                if (cancelled.getAsBoolean()) { out.close(); Files.deleteIfExists(part); return null; }
                out.write(buf, 0, n);
                md.update(buf, 0, n);
                total += n;
                progress.accept(total);
            }
        } catch (IOException e) {
            Files.deleteIfExists(part);
            throw e;
        }
        String got = hex(md.digest());
        if (!got.equalsIgnoreCase(r.sha256())) {
            Files.deleteIfExists(part);
            throw new IOException("내려받은 파일의 체크섬이 맞지 않습니다 (손상되었거나 변조됨)");
        }
        Files.move(part, zip, StandardCopyOption.REPLACE_EXISTING);
        return zip;
    }

    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }

    public static Path updateDir() { return Settings.appDir().resolve("update"); }

    // ------------------------------------------------------------------ 적용

    /** exe 로 설치된 경우 설치 폴더(= table_extract.exe 가 있는 폴더). 개발 실행이면 null. */
    public static Path installDir() {
        String p = System.getProperty("jpackage.app-path");
        Path exe = null;
        if (p != null && !p.isBlank()) exe = Path.of(p);
        else exe = ProcessHandle.current().info().command().map(Path::of).orElse(null);
        if (exe == null || !exe.getFileName().toString().equalsIgnoreCase("table_extract.exe")) return null;
        return exe.getParent();
    }

    /** 설치 폴더에 쓸 수 있는지(Program Files 같은 곳이면 false). */
    public static boolean canApply() {
        Path d = installDir();
        if (d == null || !Files.isDirectory(d)) return false;
        try {
            Path t = Files.createTempFile(d, ".upd", ".tmp");
            Files.deleteIfExists(t);
            return true;
        } catch (IOException | RuntimeException e) { return false; }
    }

    /**
     * 보조 스크립트를 띄운다. 호출한 쪽은 곧바로 프로그램을 종료해야 한다.
     * 스크립트: 종료 대기 → zip 풀기 → 설치 폴더에 덮어쓰기(옛 jar 정리) → (restart 면) 다시 실행.
     */
    public static void apply(Path zip, boolean restart) throws IOException {
        Path dir = installDir();
        if (dir == null) throw new IOException("설치된 exe 가 아니라서 자동으로 적용할 수 없습니다");
        Path exe = dir.resolve("table_extract.exe");
        Path script = updateDir().resolve("apply.ps1");
        Files.createDirectories(script.getParent());
        // Windows PowerShell 5.1 은 BOM 없는 파일을 ANSI 로 읽으므로 UTF-8 BOM 을 붙인다.
        Files.write(script, ("﻿" + SCRIPT).getBytes(StandardCharsets.UTF_8));
        ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
                "-File", script.toString(), "-ProcId", String.valueOf(ProcessHandle.current().pid()),
                "-Zip", zip.toString(), "-Dir", dir.toString(), "-Exe", exe.toString(), "-Restart", restart ? "1" : "0");
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
        pb.start();
        AppLog.info("업데이트 적용 스크립트 시작: " + zip.getFileName());
    }

    private static final String SCRIPT = String.join("\r\n",
            "param([int]$ProcId,[string]$Zip,[string]$Dir,[string]$Exe,[int]$Restart)",
            "$ErrorActionPreference = 'Stop'",
            "$log = Join-Path (Split-Path $Zip) 'update.log'",
            "function L($m) { Add-Content -Path $log -Value ((Get-Date -Format s) + ' ' + $m) -Encoding UTF8 }",
            "$stage = $null",
            "try {",
            "  L ('start pid=' + $ProcId + ' dir=' + $Dir)",
            "  try { Wait-Process -Id $ProcId -Timeout 60 -ErrorAction SilentlyContinue } catch { }",
            "  $stage = Join-Path $env:TEMP ('te_upd_' + [guid]::NewGuid().ToString('N'))",
            "  Expand-Archive -LiteralPath $Zip -DestinationPath $stage -Force",
            "  $src = Join-Path $stage 'table_extract'",
            "  if (-not (Test-Path (Join-Path $src 'table_extract.exe'))) { throw 'zip layout (table_extract\\table_extract.exe not found)' }",
            "  robocopy $src $Dir /E /IS /IT /R:10 /W:2 /NFL /NDL /NJH /NJS /NP | Out-Null",
            "  if ($LASTEXITCODE -ge 8) { throw ('robocopy exit ' + $LASTEXITCODE) }",
            "  # 새 버전에 없는 옛 앱 jar 정리",
            "  $newJars = @(Get-ChildItem (Join-Path $src 'app') -Filter 'table_extract-*.jar' | ForEach-Object { $_.Name })",
            "  Get-ChildItem (Join-Path $Dir 'app') -Filter 'table_extract-*.jar' -ErrorAction SilentlyContinue | Where-Object { $newJars -notcontains $_.Name } | Remove-Item -Force -ErrorAction SilentlyContinue",
            "  Remove-Item $Zip -Force -ErrorAction SilentlyContinue",
            "  L 'ok'",
            "} catch {",
            "  L ('FAIL ' + $_)",
            "  try { Add-Type -AssemblyName PresentationFramework; [void][System.Windows.MessageBox]::Show('업데이트를 적용하지 못했습니다. 이전 버전으로 계속 실행합니다.' + [Environment]::NewLine + $_, 'HWP 표 변환기') } catch { }",
            "} finally {",
            "  if ($stage) { Remove-Item $stage -Recurse -Force -ErrorAction SilentlyContinue }",
            "  if ($Restart -eq 1) { Start-Process -FilePath $Exe }",
            "}",
            "");
}
