# MultiverseVPN for Android

MultiverseVPN connects Android apps to an Outline-compatible server using a static Shadowsocks access key. It runs its own Android VPN service. You can install it alongside Outline Client. Android allows one active VPN per user at a time.

## Try it on your phone

1. Install the debug APK from `app/build/outputs/apk/debug/app-debug.apk` on an Android 8.0 or newer device. The APK includes ARM and x86 native libraries for both 32-bit and 64-bit devices.
2. Get a personal access key from a server operator you trust, or create one in Outline Manager. Copy the **access key** beginning with `ss://`. The Manager administration URL must stay private.
3. Open MultiverseVPN, choose the profile for your server, and add its key. Choose **Connect** and accept Android's VPN permission prompt.
4. In a browser, check your public IP before and after connecting. The connected IP should be the outbound IP of the server named in your key. Choose **Disconnect** to return to your usual connection.

A custom domain and paid DNS are optional for this setup. Testing with a key supplied by a trusted operator requires no server purchase.

This version supports static `ss://` keys. It routes IPv4 TCP and UDP from other apps and blocks IPv6 while connected. At startup, it checks the key by making a DNS query for `example.com` through the proxy. Your server must be able to reach Cloudflare or Google DNS on TCP port 53. For access to other sites, the VPN supplies those resolvers to Android.

## Locations and access

The app has six profiles. Singapore has one free profile and two independent VIP profiles. Japan, the United States, and Thailand each have one VIP profile. The exit country depends on the server behind each access key. You can import keys on the phone or supply them with Firebase. A locally imported key takes priority for its profile. Removing it lets the app use the managed key if one is available. The app encrypts locally stored profile keys using Android Keystore and disables app backups.

For a private pilot, issue one key per person and server in Outline Manager. Singapore Free and VIP can share a server with different per-key allowances. Set limits or revoke keys on the server. The Android app does not sell subscriptions or provision servers. A public paid service would also need a backend to verify purchases and manage access.

### Import several test keys on one phone

Copy the private JSON key file to your phone. Open **MultiverseVPN → Import key file**, select the file, review the listed profiles, and confirm. Each entry maps a profile ID to its complete static `ss://` key. Importing replaces the local keys for the listed profiles together. After importing, you can remove the plaintext transfer copy from your phone. No Firebase project is required for this flow.

## Set up Firebase for the free profile

Firebase can deliver server names and an optional shared free key to installed apps. An Outline-compatible server handles the VPN traffic. You can use a key supplied by someone who operates a server, or rent a VPS to run your own. The manual key flow works without Firebase.

1. In the [Firebase console](https://console.firebase.google.com/), create or select a project. Open **Project settings → General → Your apps → Add app**, choose **Android**, and enter the package name `com.multiversevpn.app`.
2. Download the Android app configuration file `google-services.json`. Put it at `app/google-services.json` beside `app/build.gradle`. The Firebase dependencies and plugin are already in the project. Rebuild the APK with `.\gradlew.bat :app:assembleDebug` and install it on your phone.
3. In Firebase, open **Remote Config**. Add the parameters below using the exact names and types. Keep their default conditions so every installation can read them.

   | Parameter | Type | Value |
   | --- | --- | --- |
   | `vpn_server_names` | JSON | A map of profile IDs to display names, as shown below. |
   | `vpn_free_access_key` | String | A static `ss://` access key for Singapore Free. Leave empty to offer manual import only for this profile. |
   | `vpn_vip_enabled` | Boolean | Start with `false`. Enable this after setting up private VIP access below. |

   Use this example value for `vpn_server_names`.

   ```json
   {
     "sg-free": "Singapore",
     "sg-vip": "Singapore",
     "sg-vip-2": "Singapore 2",
     "jp-vip": "Japan",
     "us-vip": "United States",
     "th-vip": "Thailand"
   }
   ```

4. Click **Publish changes**. Open MultiverseVPN and tap **Refresh** under **Server sync**. Choose the free profile and tap **Connect** if it has a key. The app fetches new Remote Config values at most once per minute.

For a new project, you can import the [starter client template](firebase/remoteconfig.template.json) from the Remote Config menu, enter your shared free key, and publish. For a project with existing parameters, add the three parameters individually to preserve the current configuration. The app adds its own Free and VIP badges to your display names.

**Every installation can read and copy Remote Config values.** Put only a key intended for public sharing in `vpn_free_access_key`. Everyone using that key shares its Outline data allowance. Keep VIP keys and the Outline Manager administration URL private. Free-only setup uses Remote Config and can leave Anonymous Authentication and Firestore disabled. [Firebase Remote Config parameters](https://firebase.google.com/docs/remote-config/parameters)

## Optional private VIP access

1. In the same Firebase project, open **Authentication → Sign-in method**, enable **Anonymous**, and save.
2. In **Firestore Database**, create the **(default)** database in production mode if it does not already exist. In **Rules**, apply [the included Firestore rules](firebase/firestore.rules) and click **Publish**. In an existing database, merge the scoped `match /vpnAccess/{uid}` block into the database's current rules. Review overlapping rules, including wildcard grants, because any matching allow rule grants access. Each signed-in installation should only be able to get its own document. All client list and write operations for this collection should stay denied. [Firestore rules structure](https://firebase.google.com/docs/firestore/security/rules-structure)
3. In **Remote Config**, change `vpn_vip_enabled` to `true` and **Publish changes**. On the phone, tap **Server sync → Refresh**, then **Show app ID → Copy ID**. The value in the **App installation ID** dialog is the current anonymous Firebase Authentication UID. The user can give it to the person managing their server access. Clearing app data or reinstalling can give the installation a new UID.
4. In the Firestore **Data** tab, create a collection named `vpnAccess`. Add a document with the copied UID as its document ID. Add a **string** field for each VIP server you want to grant. For example, name the field `jp-vip` and set its value to that person's Japan `ss://` access key. Other supported field names are `sg-vip`, `sg-vip-2`, `us-vip`, and `th-vip`. The private test key file uses these same field names. Use a separate key for each person and server so you can revoke access individually.
5. On the phone, tap **Refresh**, select the assigned region, and tap **Connect**. To withdraw access, revoke the user's key in Outline Manager and delete the corresponding Firestore field. Deleting a Firestore field alone leaves copies of the key usable on the server.

## Build

Open this directory in Android Studio, or use the Gradle wrapper with Android SDK 36 installed:

```powershell
.\gradlew.bat :app:assembleDebug
```

To install the build on a connected test device with USB debugging enabled, run `.\gradlew.bat :app:installDebug`. The debug APK is for local testing. A public release requires your own release signing key.

The prebuilt native libraries live in `app/src/main/jniLibs`. To rebuild them on Windows, install Go 1.25 or newer and an Android NDK, then run `.\engine\build.ps1 -Ndk "C:\path\to\ndk"` before rebuilding the APK. The tunnel uses the Outline SDK. Its third-party licenses are bundled under `assets/licenses`.

## References

- [Set up a server in Outline Manager](https://developer.getoutline.org/vpn/getting-started/server-setup-manager/)
- [Set an Outline access key's data limit](https://support.getoutline.org/manager/server-management/data-limits/)
- [Android VPN guide](https://developer.android.com/develop/connectivity/vpn)
