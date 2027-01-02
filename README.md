# Privacy choices banner for Android

An **early version**. It has been tested on simulated phones only: no real phone, and nobody has
listened to it with a screen reader. Version `0.2.0` is the current one. What is new
in it is on the [releases page](https://github.com/documarium/consent-kit-android/releases).

A native screen that asks your app's users what they allow, drawn from the settings on your Apps page
in Documarium. Android 8 and later. No web view, no library beyond the platform, no device ID.

## Add it

```groovy
// settings.gradle, inside dependencyResolutionManagement { repositories { ... } }
exclusiveContent {
    forRepository { maven { url = uri('https://cdn.documarium.com/android/') } }
    filter { includeGroup 'com.documarium' }
}
```

```groovy
// your app's build.gradle
dependencies {
    implementation 'com.documarium:consent:0.2.0'
}
```

A starting file at `src/main/assets/consent-start.json` is what a first launch without a connection
shows. Download it on your Apps page, under *For your developer*, and again before each release of
your app. Without it, such a launch shows nothing and allows nothing.

## Use it

```java
// Application.onCreate, before anything optional.
ConsentKit.start(this, "your app key");

// Your first screen.
ConsentKit.showIfNeeded(this);

// Before anything optional, and again whenever it changes.
ConsentKit.onChange(allowed -> {
    if (allowed.contains(Purpose.ANALYTICS)) { /* start analytics */ }
});

// A "Privacy choices" row in your settings.
ConsentKit.openChoices(this);
```

`ConsentKit.isAllowed(purpose)` answers from any thread. **Anything not known is a no.** Where the law asks only for a notice
for a purpose (all of them in the United States, some in Switzerland and Canada), that purpose is
allowed until the person says no; otherwise it is not allowed until a yes. The kit
cannot stop a service your app starts anyway: your code has to wait for the yes.

`ConsentKit.onChange` keeps your listener until you remove it: a screen keeps what it returns and
calls `remove()` in `onDestroy`; a listener for the whole app belongs in your `Application`.

The kit works in your app's main process only. In another process of the same app (a service with
`android:process`, a web view of its own) it stores, asks and sends nothing and every answer is no,
so two copies can never write over each other. Start services that wait for the yes from the main
process.

## Services that start by themselves

Firebase Analytics, Crashlytics, Meta and Sentry start before your code runs unless your manifest
stops them. The kit brings a lint check, `ConsentKitAutoStart`, that refuses a release build while
one of them still starts by itself, and names the line to add. It cannot see whether your code waits
for the yes. The check has been run with Android Gradle plugin 8.2.2 and 8.13.2; do not count on it
with an older one.

Meta's SDK has to have its starting provider taken out (`tools:node="remove"`), not only its
automatic start switched off: the provider reaches Meta's servers before your code runs. Start the
SDK yourself after a yes, as the sample's `MetaLines` does.

## Lines for each service

The [sample app](sample/src/services) has the lines for AppsFlyer 7, Firebase, Meta and Adjust, each
with the service's own page it was read from and the date. They compile against each service's newest
release on every build here. **Nobody has run them in a customer's app.**

Take out the lines that start these services in your app today, or they run before the answer. Your
own calls to them have to wait for the same yes: Meta's SDK throws until `MetaLines` has started it.
`ReadyLines` does nothing outside your app's main process, where Firebase is not set up.

AppsFlyer's own manifest turns Android's backup on. If your app has it off, keep it off with
`android:allowBackup="false" tools:replace="android:allowBackup"`, as the sample does.

## A banner you are trying

A banner that is being tried shows only in a debug build, under the strictest rule, and its records
are marked as trial records.

## What it keeps and sends

- Keeps, in the app's private files (not backed up): the settings it last read, the choice made, and
  choices still waiting to be sent.
- Asks `consent.documarium.com` for your banner's settings.
- Sends each choice: what was chosen, when, the language, the versions, "Android", whether the build
  is a debug build, your app's version, and a random consent ID made at the first choice. The server
  notes the country and region the choice came from. It does not store the IP address.

For Google Play's Data safety form, our reading is: *Device or other IDs* (the random consent ID) and
*Approximate location*, collected, not shared, sent encrypted, and deletable by asking you (you can
erase by consent ID). **We drafted this; no lawyer has reviewed it. Check it against your own app.**

## What it is not for

Apps that show personalised Google ads (Google takes the answer for those only from a tool it has
certified, and this is not one), apps made for children, TVs, watches and game engines. Flutter and
React Native are not supported yet.

## Support

hello@documarium.com. Security reports: see [SECURITY.md](SECURITY.md).

## Build and test

`./gradlew :consentkit:testDebugUnitTest :lint:test :consentkit:lintDebug`. Screen tests on a phone:
`tools/phone-tests.sh`. No release can be built while the words or looks still await approval.

## Licence

Apache-2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). The Documarium name and logo are not part of
that licence.
