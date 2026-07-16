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

# Non-Robolectric unit tests (domain, backup, importer, view models).
test-fast:
	$(GRADLE) :app:testDebugUnitTest \
		--tests "com.example.quickcooking.data.backup.*" \
		--tests "com.example.quickcooking.data.import.*" \
		--tests "com.example.quickcooking.domain.*" \
		--tests "com.example.quickcooking.theme.*" \
		--tests "com.example.quickcooking.ui.*"

install:
	$(GRADLE) :app:installDebug

clean:
	$(GRADLE) clean
