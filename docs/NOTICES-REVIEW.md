# Review of the notices bundled in Google Play libraries

**[NOT LEGAL ADVICE]** This page reports what the notice texts say. Anything about what a text *means* for us is marked **[NOT LEGAL ADVICE]** or **[UNVERIFIED]**. Nothing here is a legal conclusion. Section 4 lists the questions for Ko or a lawyer.

- **Scope:** all **142 notices** (**80 different texts**) that ship in `playRelease` builds made with `-PplayBilling=true` (see [PRICING §6](PRICING.md#6-third-party-notice-for-the-play-billing-library)). Per library: Billing 9.1.0 65, `play-services-basement` 18.9.0 17, `-base` 18.5.0 16, `-tasks` 18.2.0 16, `-location` 19.0.0 16, `-places-placereport` 17.0.0 11, `transport-runtime` 3.1.8 1. The indexes in `transport-api`, `transport-backend-cct` and `firebase-encoders-json` are empty.
- **Source:** `third_party_licenses.json/.txt` read directly from those AARs in the Gradle cache. No build was run. The texts are the same ones `:app:playReleaseBundledNotices` copies into the app. Reviewed 2026-10-29.
- **Method:** a script grouped every text and searched for licence names and key terms. We then read each text that matched or wasn't plain Apache/MIT/BSD. All 60 Apache texts are the standard Apache-2.0 text, apart from a copyright line or a different line-wrap (word-level diff).

## 1. Licence families

| Family | Texts | Notices | Libraries (notices) | Notice names |
|---|---:|---:|---|---|
| Apache-2.0 | 60 | 106 | billing 56, location 13, basement 12, base 11, tasks 11, placereport 2, transport-runtime 1 | 37 "AndroidX … library" notices, apksig, Dagger (2 texts), Error Prone, Firebase, flatbuffers, Google Auto, gsfclient, Guava JDK5/JDK7, HighwayHash, J2ObjC (location's text only), JSR 250, JSR 330, Jakarta Inject, java_annotations, JSpecify, JsInterop Annotations, Kotlin coroutines, kotlinx_atomicfu, kotlinx_serialization, SafeParcelable library, safeparcel |
| BSD-3-Clause | 8 | 13 | billing 4, placereport 5, base/basement/location/tasks 1 each | JSR 305, Protocol Buffers, Protocol Buffers for Java, "kotlin" (lower-case; its text is Google's 2008 Protocol Buffers BSD licence), Protobuf Nano, PCRE, RE2, darts_clone |
| MIT | 2 | 10 | billing, base, basement, location, tasks (2 each) | Animal Sniffer, Checker Framework Annotations |
| Multi-licence bundle: J2ObjC | 2 | 4 | billing, base, basement, tasks | J2ObjC (see F3) |
| Multi-licence bundle: Kotlin | 3 | 4 | billing, base, basement, tasks | Kotlin (see F4) |
| Multi-licence bundle: ICU4C (Unicode/ICU + others) | 1 | 1 | placereport | ICU4C (see F6) |
| Android SDK License (Google) | 1 | 1 | billing | Android SDK Platforms (see F1) |
| GPL with linking exception | 1 | 1 | placereport | STL (see F5) |
| zlib | 1 | 1 | placereport | zlib |
| Lucent permissive (UTF-8 library) | 1 | 1 | placereport | UTF |
| **Total** | **80** | **142** | | |

## 2. Flagged items

**F1. Android SDK License: custom Google terms, field of use, export.** Billing, notice "Android SDK Platforms" (the "Android Software Development Kit License Agreement", dated April 10, 2009). The Billing and Play services POMs also name this licence (see [LICENSE-NOTES](../LICENSE-NOTES.md)).
- §3.1 says: "license to use the SDK solely to develop applications to run on the Android platform".
- §3.3 says: "you may not copy …, modify, adapt, redistribute … or create derivative works of the SDK … combine any part of the SDK with other software, or distribute any software or device incorporating a part of the SDK", each prefixed with "Except to the extent required by applicable third party licenses".
- Other terms: §4.3 (privacy notice to users), §12 (indemnity), §14.5 "THE SDK IS SUBJECT TO UNITED STATES EXPORT LAWS AND REGULATIONS", and §14.7 (California law, Santa Clara courts).
- Why it matters: this is the only notice with a field-of-use limit, export terms and a choice of law. It is also the licence listed for the code we actually ship in a paid closed-source app. How §3.3 applies to a Google library that is meant to be shipped is **[UNVERIFIED] [NOT LEGAL ADVICE]**.

**F2. Apache-2.0 NOTICE files (§4d) and patent termination (§3).** All 60 Apache texts (106 notices).
- §4(d): "If the Work includes a "NOTICE" text file … any Derivative Works that You distribute must include a readable copy of the attribution notices contained within such NOTICE file".
- §3: "If You institute patent litigation … then any patent licenses granted to You under this License for that Work shall terminate".
- Fact: none of the 60 texts includes the contents of a NOTICE file. Their only additions are copyright lines ("The Android Open Source Project", "Google Inc.").
- Why it matters: if an upstream project has a NOTICE file and its code is compiled into these AARs, §4(d) text might be missing from what we show. We didn't check upstream NOTICE files **[UNVERIFIED]**.

**F3. J2ObjC: GPL + Classpath exception, APSL 2.0, CPL 1.0.** Billing, base, basement and tasks each carry an 81 KB text. Billing's copy only adds the line "Source code available at https://github.com/google/j2objc". Location's J2ObjC notice is plain Apache-2.0. Besides Apache, BSD, MIT and ICU/Unicode, the bundle includes:
- **GPL-2.0 with the Oracle "Classpath" exception:** "permission to link this library with independent modules to produce an executable, regardless of the license terms of these independent modules".
- **Apple Public Source License 2.0:**
  - §2.2(c): "If You Externally Deploy Your Modifications, You must make Source Code of all Your Externally Deployed Modifications … available".
  - §2.3: if you "Externally Deploy Covered Code … in object code … You must include a prominent notice, in the code itself as well as in related documentation, stating that Source Code of the Covered Code is available".
  - §12.1(c): the licence ends if "You … commence an action for patent infringement against Apple".
- **Common Public License 1.0:** "If Recipient institutes patent litigation against a Contributor … any patent licenses granted by that Contributor … shall terminate".
- **IPADIC/ICOT dictionary terms:** distribution must "neither violate or otherwise contravene any of the laws and regulations of the countries having jurisdiction".
- Why it matters: these are copyleft or notice-display duties. The text doesn't say whether any GPL, APSL or CPL code is in the AARs **[UNVERIFIED]**.

**F4. Kotlin: LGPL, NPL/MPL 1.1/GPL, EPL 1.0, CC0.** There are three different texts named "Kotlin". All three contain Apache-2.0 (for "Files: kotlinc/*"), MIT, BSD (ASM), Boost 1.0 and EPL-1.0. The EPL text includes the clause "If Recipient institutes patent litigation … rights granted under Section 2(b) shall terminate". Each copy adds more:
- **Billing's copy:** only the licences above.
- **base, tasks and basement copies:**
  - "Files: kotlinc/lib/trove4j.jar" under **LGPL-2.1**.
  - "The version of Rhino used in GWT is licensed under a dual license, Netscape Public License 1.1 / GNU General Public License". The NPL is MPL 1.1 plus amendments. MPL §8.2 has a patent-litigation clause.
- **basement's copy also adds:** **CC0 1.0**.
- Why it matters: LGPL and GPL are copyleft. The file paths named (`kotlinc/…`) are Kotlin compiler files. Whether any of that code is in the app is **[UNVERIFIED]**.

**F5. STL (GPL with exception).** placereport, notice "STL": "licensed under the GPL, with the following exception: … this file does not by itself cause the resulting executable to be covered by the GNU General Public License. This exception does not however invalidate any other reasons why the executable file might be covered". Why it matters: this is the GPL family. The exception is the key term **[NOT LEGAL ADVICE]**.

**F6. ICU4C / Unicode: modification notice and name use.** placereport, notice "ICU4C"; J2ObjC (F3) contains the same terms. It requires "clear notice in each modified Data File or in the Software … that the data or software has been modified". It also says "the name of a copyright holder shall not be used in advertising or otherwise to promote the sale". That is a ban on using names to endorse, not the old BSD advertising clause. The text also contains the ICOT condition from F3.

**F7. Attribution and notice-display duties (all permissive families).**
- BSD-3: "Redistributions in binary form must reproduce the above copyright notice … in the documentation and/or other materials provided with the distribution".
- MIT: "shall be included in all copies or substantial portions".
- UTF: "this entire notice is included in all copies … and in all copies of the supporting documentation".
- zlib: "This notice may not be removed or altered from any source distribution"; an acknowledgment "would be appreciated but is not required".
- We show all 142 texts in Settings › About › Open-source licences (#74). Whether an in-app screen counts as "documentation and/or other materials" is **[UNVERIFIED] [NOT LEGAL ADVICE]**.

**F8. placereport's notices don't match its contents.** `play-services-places-placereport` 17.0.0 lists 11 notices, including the native libraries ICU4C, PCRE, RE2, STL, zlib and UTF. But its AAR has a 2-class `classes.jar` and no `jni/` or `.so` files. The notices don't say which code they cover. We ship them all anyway.

**Searched for and not found:**
- The BSD-4 advertising clause ("All advertising materials mentioning", 0 hits).
- CDDL, MPL-2.0 and "Good, not Evil" (0 hits).
- Any non-commercial licence: "noncommercial" appears only in GPL-2.0 §3(c) inside the J2ObjC and Kotlin texts ("allowed only for noncommercial distribution"), which is one of GPL's source-offer options.
- Export terms other than F1.

## 3. What we already do (facts from the merged code)

- All 142 notices ship byte for byte in Billing builds. `scripts/check-bundled-notices.sh` fails the build if one is missing. Builds without Billing ship none.
- Nothing in this review changes code, versions or the in-app list.

## 4. Needs Ko / a lawyer

1. **Android SDK License (F1).** Is shipping Billing and Play services in a paid closed-source app fine under §3.1/§3.3? What do §14.5 export and §14.7 governing law mean for the countries we sell in? Does anyone need to formally accept the SDK terms? **[UNVERIFIED]**
2. **Copyleft (F3–F5).** Confirm whether any GPL, LGPL (trove4j), NPL/MPL (Rhino), APSL, CPL or EPL code actually ends up in our APK. If APSL code does, §2.3 requires a "prominent notice … in the code itself" that source is available. **[UNVERIFIED]**
3. **Apache §4(d) (F2).** Do any compiled-in Apache projects have NOTICE files whose text we need to show? **[UNVERIFIED]**
4. **Where notices must appear (F7).** Is the in-app licences screen enough, or do the store listing or website also need the texts? **[NOT LEGAL ADVICE]**
5. **Patent clauses (F2–F4).** Apache §3, CPL, EPL, APSL §12.1(c) and MPL §8.2 end rights if *we* start patent litigation. Ko should know this before any patent dispute. **[NOT LEGAL ADVICE]**
6. **ICOT and export conditions (F1, F3, F6).** Do they need anything beyond normal Play distribution? **[UNVERIFIED]**
7. **Redo after every Billing or Play services version bump.** The texts change with versions.
