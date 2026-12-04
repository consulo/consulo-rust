/*
 * Use of this source code is governed by the MIT license that can be
 * found in the LICENSE file.
 */

package org.rust.toml.crates.local;

import consulo.annotation.component.ComponentScope;
import consulo.annotation.component.ServiceAPI;
import consulo.application.ApplicationManager;
import io.github.milkdrinkers.javasemver.Version;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import org.rust.stdext.RsResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The crates of crates.io, for the completion and the inspections of Cargo.toml.
 */
@ServiceAPI(ComponentScope.APPLICATION)
public interface CratesLocalIndexService {

    /**
     * @return the crate, {@code null} when crates.io has no crate of the name, or {@link Error#NOT_YET_LOADED} while it
     * is being fetched
     */
    @Nonnull
    RsResult<CargoRegistryCrate, Error> getCrate(@Nonnull String crateName);

    /**
     * @return the names of the crates known without asking crates.io: the ones Cargo has fetched on this machine and the
     * ones fetched here
     */
    @Nonnull
    RsResult<List<String>, Error> getAllCrateNames();

    @Nonnull
    static CratesLocalIndexService getInstance() {
        return ApplicationManager.getApplication().getService(CratesLocalIndexService.class);
    }

    @Nullable
    static CratesLocalIndexService getInstanceIfCreated() {
        return ApplicationManager.getApplication().getInstanceIfCreated(CratesLocalIndexService.class);
    }

    abstract class Error {
        /**
         * The crate is being fetched from the index: ask again later, the analysis restarts once it is there.
         */
        public static final Error NOT_YET_LOADED = new Error() {
            @Override
            public String toString() {
                return "CratesLocalIndexService.Error.NotYetLoaded(The crate is not yet loaded)";
            }
        };

        public static final Error DISPOSED = new Error() {
            @Override
            public String toString() {
                return "CratesLocalIndexService.Error.Disposed(The service has been disposed)";
            }
        };
    }

    class CargoRegistryCrate {
        private final List<CargoRegistryCrateVersion> myVersions;

        public CargoRegistryCrate(@Nonnull List<CargoRegistryCrateVersion> versions) {
            myVersions = versions;
        }

        @Nonnull
        public List<CargoRegistryCrateVersion> getVersions() {
            return myVersions;
        }

        @Nonnull
        public List<CargoRegistryCrateVersion> getSortedVersions() {
            List<CargoRegistryCrateVersion> sorted = new ArrayList<>(myVersions);
            sorted.sort(Comparator.comparing(CargoRegistryCrateVersion::getSemanticVersion,
                Comparator.nullsLast(Comparator.naturalOrder())));
            return sorted;
        }

        
        @Nonnull
        public static CargoRegistryCrate of(@Nonnull String... versions) {
            List<CargoRegistryCrateVersion> versionList = new ArrayList<>();
            for (String v : versions) {
                versionList.add(new CargoRegistryCrateVersion(v, false, Collections.emptyList()));
            }
            return new CargoRegistryCrate(versionList);
        }
    }

    class CargoRegistryCrateVersion {
        private final String myVersion;
        private final boolean myIsYanked;
        private final List<String> myFeatures;

        public CargoRegistryCrateVersion(@Nonnull String version, boolean isYanked, @Nonnull List<String> features) {
            myVersion = version;
            myIsYanked = isYanked;
            myFeatures = features;
        }

        @Nonnull
        public String getVersion() {
            return myVersion;
        }

        public boolean isYanked() {
            return myIsYanked;
        }

        @Nonnull
        public List<String> getFeatures() {
            return myFeatures;
        }

        /**
         * The version as published, its pre-release kept - {@code 1.0.0-alpha.5} is not {@code 1.0.0}; what is not
         * valid semver is read as loosely as it goes.
         */
        @Nullable
        public Version getSemanticVersion() {
            return Version.parseOptional(myVersion).or(() -> Version.coerce(myVersion)).orElse(null);
        }
    }
}
