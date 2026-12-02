GRADLE := java -jar gradle/wrapper/gradle-wrapper.jar
VERSION_BUILD := $(shell git rev-parse --short HEAD)

.PHONY: build apk test test-fast clean install

build apk: clean
	$(GRADLE) :app:assembleRelease
	mv ./app/build/outputs/apk/release/app-release.apk ./app/build/outputs/apk/release/QuickCook-$(VERSION_BUILD).apk

# Full unit test suite. Robolectric-backed tests (RecipeDaoTest,
# RoomRecipeRepositoryTest) need JDK <= 21; on JDK 26 they fail to instrument.
test:
	$(GRADLE) :app:testDebugUnitTest

# Non-Robolectric unit tests (domain, backup, importer, image, discover, view models).
test-fast:
	$(GRADLE) :app:testDebugUnitTest \
		--tests "com.github.abelnightroad.data.backup.*" \
		--tests "com.github.abelnightroad.data.db.RecipeMappersTest" \
		--tests "com.github.abelnightroad.data.discover.*" \
		--tests "com.github.abelnightroad.data.image.*" \
		--tests "com.github.abelnightroad.data.import.*" \
		--tests "com.github.abelnightroad.data.update.*" \
		--tests "com.github.abelnightroad.domain.*" \
		--tests "com.github.abelnightroad.theme.*" \
		--tests "com.github.abelnightroad.ui.*"

install:
	$(GRADLE) :app:installDebug

clean:
	$(GRADLE) clean
