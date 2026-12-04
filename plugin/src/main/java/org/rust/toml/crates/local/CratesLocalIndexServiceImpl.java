/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.toml.crates.local;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import consulo.annotation.component.ServiceImpl;
import consulo.application.util.concurrent.AppExecutorUtil;
import consulo.application.util.registry.Registry;
import consulo.disposer.Disposable;
import consulo.http.HttpRequests;
import consulo.http.HttpStatusException;
import consulo.language.editor.DaemonCodeAnalyzer;
import consulo.logging.Logger;
import consulo.process.local.EnvironmentUtil;
import consulo.project.Project;
import consulo.project.ProjectManager;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.rust.ide.utils.IoUtil;
import org.rust.stdext.RsResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * The crates of crates.io from its sparse index - the one Cargo itself reads - one small file per crate, fetched when a
 * crate is asked for, never all of them: no git index, no Cargo run, so nothing here waits for or holds the locks of
 * Cargo.
 * <p>
 * A crate is taken from memory, else from the cache Cargo keeps of the sparse index on this machine (what it has
 * fetched for the builds), else it is fetched from {@code index.crates.io} in the background - meanwhile the answer is
 * {@link Error#NOT_YET_LOADED}, and the analysis restarts once the crate is there. What is older than the update
 * interval is fetched again in the background, the old answer standing until then.
 */
@Singleton
@ServiceImpl
public class CratesLocalIndexServiceImpl implements CratesLocalIndexService, Disposable {
    private static final Logger LOG = Logger.getInstance(CratesLocalIndexServiceImpl.class);

    private static final String SPARSE_INDEX_URL = "https://index.crates.io/";
    private static final String CARGO_SPARSE_CACHE_PREFIX = "index.crates.io-";
    private static final int CARGO_CACHE_VERSION = 3;
    private static final int CARGO_CACHE_HEADER_LENGTH = 5;
    private static final int DEFAULT_UPDATE_INTERVAL_MIN = 60;
    private static final long CARGO_CACHE_RESCAN_MILLIS = TimeUnit.MINUTES.toMillis(1);
    private static final int MAX_PARALLEL_FETCHES = 4;

    private static final ObjectMapper JSON = JsonMapper.builder()
        .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
        .build();

    private final ExecutorService myExecutor;
    private final ConcurrentMap<String, CachedCrate> myCrates = new ConcurrentHashMap<>();
    private final Set<String> myFetching = ConcurrentHashMap.newKeySet();
    private volatile boolean myDisposed;

    private volatile @Nullable CargoCache myCargoCache;

    @Inject
    public CratesLocalIndexServiceImpl() {
        myExecutor = AppExecutorUtil.createBoundedApplicationPoolExecutor("Crates.io sparse index", MAX_PARALLEL_FETCHES);
    }

    @Nonnull
    @Override
    public RsResult<CargoRegistryCrate, Error> getCrate(@Nonnull String crateName) {
        if (myDisposed) {
            return new RsResult.Err<>(Error.DISPOSED);
        }

        String name = crateName.toLowerCase(Locale.ROOT);
        if (indexPath(name) == null) {
            return new RsResult.Ok<>(null);
        }

        CachedCrate cached = myCrates.get(name);
        if (cached == null) {
            cached = readFromCargoCache(name);
            if (cached != null) {
                CachedCrate raced = myCrates.putIfAbsent(name, cached);
                if (raced != null) {
                    cached = raced;
                }
            }
        }

        if (cached == null) {
            fetchLater(name);
            return new RsResult.Err<>(Error.NOT_YET_LOADED);
        }

        if (isOutdated(cached)) {
            fetchLater(name);
        }
        return new RsResult.Ok<>(cached.crate());
    }

    @Nonnull
    @Override
    public RsResult<List<String>, Error> getAllCrateNames() {
        if (myDisposed) {
            return new RsResult.Err<>(Error.DISPOSED);
        }

        Set<String> names = new LinkedHashSet<>(cargoCache().crateNames());
        for (Map.Entry<String, CachedCrate> entry : myCrates.entrySet()) {
            if (entry.getValue().crate() != null) {
                names.add(entry.getKey());
            }
        }
        return new RsResult.Ok<>(new ArrayList<>(names));
    }

    @Override
    public void dispose() {
        myDisposed = true;
        myExecutor.shutdownNow();
    }

    private void fetchLater(String name) {
        if (myDisposed || !myFetching.add(name)) {
            return;
        }

        try {
            myExecutor.execute(() -> {
                try {
                    fetch(name);
                }
                finally {
                    myFetching.remove(name);
                }
            });
        }
        catch (RuntimeException e) {
            // the executor is shut down with the service
            myFetching.remove(name);
        }
    }

    private void fetch(String name) {
        String path = indexPath(name);
        if (path == null || myDisposed) {
            return;
        }

        String text;
        try {
            text = HttpRequests.request(SPARSE_INDEX_URL + path)
                .userAgent(IoUtil.USER_AGENT)
                .gzip(true)
                .readString(null);
        }
        catch (HttpStatusException e) {
            int status = e.getStatusCode();
            // what the index has no file for is no crate of crates.io; what else failed tells nothing about the crate
            if (status == 404 || status == 410 || status == 451) {
                store(name, null);
            }
            else {
                LOG.warn("Cannot fetch crate " + name + " from the crates.io index: HTTP " + status);
            }
            return;
        }
        catch (IOException e) {
            LOG.warn("Cannot fetch crate " + name + " from the crates.io index: " + e);
            return;
        }

        List<String> lines = new ArrayList<>();
        for (String line : text.split("\n")) {
            if (!line.isBlank()) {
                lines.add(line);
            }
        }
        store(name, parseCrate(lines));
    }

    private void store(String name, @Nullable CargoRegistryCrate crate) {
        CachedCrate previous = myCrates.put(name, new CachedCrate(crate, System.currentTimeMillis()));
        if (previous == null || !sameVersions(previous.crate(), crate)) {
            restartAnalysis();
        }
    }

    private static void restartAnalysis() {
        for (Project project : ProjectManager.getInstance().getOpenProjects()) {
            if (!project.isDisposed()) {
                DaemonCodeAnalyzer.getInstance(project).restart();
            }
        }
    }

    private static boolean sameVersions(@Nullable CargoRegistryCrate a, @Nullable CargoRegistryCrate b) {
        if (a == null || b == null) {
            return a == b;
        }
        List<CargoRegistryCrateVersion> av = a.getVersions();
        List<CargoRegistryCrateVersion> bv = b.getVersions();
        if (av.size() != bv.size()) {
            return false;
        }
        for (int i = 0; i < av.size(); i++) {
            CargoRegistryCrateVersion x = av.get(i);
            CargoRegistryCrateVersion y = bv.get(i);
            if (!x.getVersion().equals(y.getVersion()) || x.isYanked() != y.isYanked()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isOutdated(CachedCrate cached) {
        int minutes = Math.max(1, Registry.intValue("org.rust.crates.local.index.update.interval", DEFAULT_UPDATE_INTERVAL_MIN));
        return System.currentTimeMillis() - cached.time() > TimeUnit.MINUTES.toMillis(minutes);
    }

    /**
     * The path of the crate in the sparse index - and in the cache Cargo keeps of it - by the length of the name: 1, 2,
     * 3/first letter, then the first two letters and the next two.
     *
     * @return {@code null} for a name no crate can have
     */
    @Nullable
    static String indexPath(String name) {
        if (name.isEmpty() || name.length() > 64) {
            return null;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '_')) {
                return null;
            }
        }

        return switch (name.length()) {
            case 1 -> "1/" + name;
            case 2 -> "2/" + name;
            case 3 -> "3/" + name.charAt(0) + "/" + name;
            default -> name.substring(0, 2) + "/" + name.substring(2, 4) + "/" + name;
        };
    }

    // the cache Cargo keeps of the sparse index

    @Nullable
    private CachedCrate readFromCargoCache(String name) {
        Path directory = cargoCache().directory();
        String path = indexPath(name);
        if (directory == null || path == null) {
            return null;
        }

        Path file = directory.resolve(path);
        if (!Files.isRegularFile(file)) {
            return null;
        }

        try {
            CargoRegistryCrate crate = parseCargoCache(Files.readAllBytes(file));
            if (crate == null) {
                return null;
            }
            return new CachedCrate(crate, Files.getLastModifiedTime(file).toMillis());
        }
        catch (IOException e) {
            LOG.warn("Cannot read " + file + ": " + e);
            return null;
        }
    }

    /**
     * Cargo's cache file of a crate: a byte of the cache version, four of the index version, the revision (the ETag the
     * index answered with) ended by a zero byte, then a version and its line of the index, each ended by a zero byte,
     * for every version of the crate.
     *
     * @return {@code null} for a file of another version of the cache
     */
    @Nullable
    static CargoRegistryCrate parseCargoCache(byte[] bytes) {
        if (bytes.length < CARGO_CACHE_HEADER_LENGTH || bytes[0] != CARGO_CACHE_VERSION) {
            return null;
        }

        int position = skipZeroTerminated(bytes, CARGO_CACHE_HEADER_LENGTH);
        List<String> lines = new ArrayList<>();
        while (position < bytes.length) {
            int versionEnd = indexOfZero(bytes, position);
            if (versionEnd < 0) {
                break;
            }
            int lineEnd = indexOfZero(bytes, versionEnd + 1);
            if (lineEnd < 0) {
                break;
            }
            lines.add(new String(bytes, versionEnd + 1, lineEnd - versionEnd - 1, StandardCharsets.UTF_8));
            position = lineEnd + 1;
        }
        return parseCrate(lines);
    }

    private static int skipZeroTerminated(byte[] bytes, int from) {
        int end = indexOfZero(bytes, from);
        return end < 0 ? bytes.length : end + 1;
    }

    private static int indexOfZero(byte[] bytes, int from) {
        for (int i = from; i < bytes.length; i++) {
            if (bytes[i] == 0) {
                return i;
            }
        }
        return -1;
    }

    private CargoCache cargoCache() {
        CargoCache cache = myCargoCache;
        if (cache == null || System.currentTimeMillis() - cache.scanTime() > CARGO_CACHE_RESCAN_MILLIS) {
            cache = scanCargoCache();
            myCargoCache = cache;
        }
        return cache;
    }

    private static CargoCache scanCargoCache() {
        long now = System.currentTimeMillis();
        Path index = Paths.get(cargoHome(), "registry", "index");
        Path directory = null;
        // the name of the directory ends with a hash Cargo has changed before: take any of crates.io's sparse index
        try (Stream<Path> children = Files.list(index)) {
            directory = children
                .filter(child -> child.getFileName().toString().startsWith(CARGO_SPARSE_CACHE_PREFIX))
                .map(child -> child.resolve(".cache"))
                .filter(Files::isDirectory)
                .findFirst()
                .orElse(null);
        }
        catch (IOException e) {
            // no registry index: Cargo has not fetched anything here yet
        }

        List<String> names = new ArrayList<>();
        if (directory != null) {
            try (Stream<Path> files = Files.walk(directory)) {
                files.filter(Files::isRegularFile).forEach(file -> names.add(file.getFileName().toString()));
            }
            catch (IOException e) {
                LOG.warn("Cannot list " + directory + ": " + e);
            }
        }
        return new CargoCache(directory, names, now);
    }

    private static String cargoHome() {
        String cargoHome = EnvironmentUtil.getValue("CARGO_HOME");
        if (cargoHome != null) {
            return cargoHome;
        }
        return Paths.get(System.getProperty("user.home"), ".cargo").toString();
    }

    // the lines of the index

    @Nullable
    private static CargoRegistryCrate parseCrate(List<String> lines) {
        List<CargoRegistryCrateVersion> versions = new ArrayList<>();
        for (String line : lines) {
            try {
                ParsedVersion parsed = JSON.readValue(line, ParsedVersion.class);
                if (parsed.vers == null) {
                    continue;
                }
                Set<String> features = new LinkedHashSet<>();
                if (parsed.features != null) {
                    features.addAll(parsed.features.keySet());
                }
                if (parsed.features2 != null) {
                    features.addAll(parsed.features2.keySet());
                }
                versions.add(new CargoRegistryCrateVersion(parsed.vers, parsed.yanked, new ArrayList<>(features)));
            }
            catch (IOException e) {
                LOG.warn("Cannot read a line of the crates.io index: " + e);
            }
        }
        return versions.isEmpty() ? null : new CargoRegistryCrate(versions);
    }

    /**
     * A line of the index: a version of a crate. {@code features2} holds the features of the newer syntax - weak and
     * namespaced dependencies - which older Cargo versions must not see.
     */
    public static class ParsedVersion {
        public @Nullable String vers;
        public boolean yanked;
        public @Nullable Map<String, List<String>> features;
        public @Nullable Map<String, List<String>> features2;
    }

    private record CachedCrate(@Nullable CargoRegistryCrate crate, long time) {
    }

    private record CargoCache(@Nullable Path directory, List<String> crateNames, long scanTime) {
    }
}
