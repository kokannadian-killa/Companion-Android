# COMPETITORS.md: companion and assistant apps on Google Play

**Internal planning only. Not listing copy.** Nothing here may be quoted in the store listing, the website or ads: comparative claims about named apps need their own legal check (see [STORE.md](STORE.md) and [LISTING.md](LISTING.md)).

Checked **2026-10-30** (America/Edmonton) against `main` @ `0a41521`. Every fact below was read on that date from the linked page, unless marked **[UNVERIFIED]** (couldn't confirm it live: the page didn't load for our fetcher, or we only saw it in a search-result summary). **[NOT LEGAL ADVICE]** applies to every policy, regulatory and legal item.

## 0. How this was read

- **Google Play listings** were fetched with `hl=en_US&gl=US`. Play returned **US dollars** (`priceCurrency: USD`). Play's web listing doesn't print individual in-app prices; it shows only a **range per item** ("$X – $Y per item"). We read the range and the content rating from the app's own data block on the listing page, not from the "similar apps" blocks on the same page.
- **Play age rating:** the US listing shows the **ESRB** label (IARC-issued), with its content descriptors.
- **Plan prices:** the developer's own pricing page where it publishes one. Where it doesn't, we use Apple's **US App Store** page for the same app (itemised in-app list, USD) as a guide. An Apple price isn't proof of the Play price.
- **Rechecked [PRICING.md](PRICING.md) §1** (2026-10-29 data): every US Play range and every Apple US plan price used there was unchanged on 2026-10-30.
- **Phone actions and device/cloud:** from the Play description and the developer's own pages. "No" means the listing and the pages we read don't claim it. It doesn't mean we proved it's absent.
- **Issues:** official sources (regulators, courts, company filings) or established outlets only.

## 1. Summary

| App (developer) | Price model; main plan, US (USD) | Play rating (US) | Developer's minimum age | Real phone actions | Runs |
|---|---|---|---|---|---|
| Replika (Luka, Inc.) | Free + subscriptions + gems. Monthly US$7.99 or US$14.99; yearly US$49.99 or US$69.99; Platinum US$89.99 (Apple US; tiers not named) | **Teen** | **18+** | No | Cloud |
| Character.AI (Character Technologies) | Free with ads + Character.AI+ US$9.99 or US$94.99; Lite US$4.99 or US$2.49 (Apple US; periods not shown) | **Teen** | **13+** (16+ EEA/UK); no open-ended chat under 18 since 2025-11-25 | No | Cloud |
| Nomi (Glimpse AI) | Free + subscriptions + credits. Standard US$15.99, quarterly US$39.99, yearly US$99.99 (Apple US) | **Mature 17+** | **18+** | No | Cloud **[UNVERIFIED]** |
| Kindroid | Free + subscriptions + credits. US$15.99, 3 months US$42.99, yearly US$159.99; Ultra US$28.99; MAX US$68.99 (Apple US) | **Mature 17+** | 18+ **[UNVERIFIED]** | No | Cloud **[UNVERIFIED]** |
| Paradot (WithFeeling.AI) | Free + "Paradot Pro" subscription; **no published plan price** (Play range US$0.49–US$69.99 only) | **Mature 17+** | **18+** | No | Cloud |
| Chai (Chai Research) | Free with ads + Pro US$9.99/week or US$159.99/yr; MAX add-on (Chai FAQ) | **Mature 17+** | "Designed for adults"; no number found **[UNVERIFIED]** | No | Cloud |
| Google Gemini (Google) — assistant | Free; paid via Google AI plans: AI Plus CA$13.99/mo, AI Pro CA$26.99/mo (served in CAD; US price **[UNVERIFIED]**) | **Teen** | **13+** (or local age); some plan uses 18+ in EEA/CH/UK | **Yes** (alarms, timers, opening apps, and more) | Cloud (plus device control) |
| Layla (Layla Network) — on-device | **Paid app US$19.99 once** + in-app items | **Everyone** | Not found **[UNVERIFIED]** | No **[UNVERIFIED]** (Python "agents") | **On device** |

## 2. Per app

### 2.1 Replika (Luka, Inc.)

- **Price (US, USD).** Play listing: free, in-app **US$0.99–US$299.99 per item** ([Play](https://play.google.com/store/apps/details?id=ai.replika.app&hl=en_US&gl=US)). Replika's help centre doesn't publish prices: *"The cost of any subscription program is shown in the app on the subscription screens and in the relevant store."* ([help](https://help.replika.com/hc/en-us/articles/39551043419149-Choosing-a-Subscription)). Apple US list: "MONTHLY" US$7.99, "Monthly" US$14.99, "YEARLY" US$49.99, "Annual" US$69.99 and US$49.99, "Replika Platinum" US$89.99, gems US$0.99–US$19.99 ([App Store US](https://apps.apple.com/us/app/id1158555867)). Which tier is which price isn't labelled on Apple's page.
- **Age.** Play (US): **Teen**, "Diverse Content: Discretion Advised", "In-App Purchases". Terms (last updated 2026-10-28): *"The Services are only for adults. If you are under 18 (or the age of majority where you live, if higher), you are not authorized to use the Services"* ([Terms](https://replika.com/legal/terms)). Apple US rates it **18+**.
- **Phone actions.** None in the listing (it lists video calls, internet search and image generation).
- **Runs.** Cloud. The terms mention *"storage space that will be allotted on our servers on your behalf"*.
- **Issues.**
  - Italy's data protection authority (Garante) fined Luka **€5 million** (decision 2025-04-10; EDPB summary dated 2025-05-21). It found no legal basis for processing, an inadequate privacy policy, and no age verification as at 2023-02-02 (*"the age verification system currently implemented … continues to be deficient"*). It also opened a new inquiry into model training ([Garante](https://www.garanteprivacy.it/home/docweb/-/docweb-display/docweb/10132048), [EDPB](https://www.edpb.europa.eu/news/ai-the-italian-supervisory-authority-fines-company-behind-chatbot-replika_en)).
  - Young People's Alliance, Encode and Tech Justice Law Project sent the **FTC a complaint** asking it to investigate *"deceptive advertising practices"* and *"dark pattern design … that contribute to emotional dependence"*. It's a petition, not an FTC action. The letter is dated "January 28th, 2024" on its face but is filed under a 2025/01 upload path ([complaint PDF](https://techjusticelaw.org/wp-content/uploads/2025/01/Complaint-and-Petition-for-Investigation-Re-Replika.pdf)).
  - Brazil's Sedigi included Replika in a preliminary review of 13 companion apps (2026-09-22; see §3).

### 2.2 Character.AI (Character Technologies, Inc.)

- **Price (US, USD).** Play: free, **contains ads**, in-app **US$0.99–US$99.99 per item** ([Play](https://play.google.com/store/apps/details?id=ai.character.app&hl=en_US&gl=US)). Apple US: Character.AI+ **US$9.99** and **US$94.99**; Lite US$4.99 and US$2.49; Charms US$0.99–US$49.99. Apple doesn't show the billing periods; monthly and yearly is likely **[UNVERIFIED]** ([App Store US](https://apps.apple.com/us/app/id1671705818)). The c.ai+ web page didn't render for our fetcher.
- **Age.** Play (US): **Teen**, "Diverse Content: Discretion Advised", "Users Interact, In-App Purchases". Terms (last updated 2025-08-27): *"If you are under 13 years old OR if you are under 16 years old and a citizen or resident in the European Economic Area (EEA) or the United Kingdom (UK), do not sign up"* ([Terms](https://policies.character.ai/tos)). Its own blog (2025-10-29): *"we will be removing the ability for users under 18 to engage in open-ended chat with AI on our platform. This change will take effect no later than November 25"* (2025) ([blog](https://blog.character.ai/u18-chat-announcement/)). Apple US rates it **18+**.
- **Phone actions.** None in the listing.
- **Runs.** Cloud. The terms mention *"storage space that will be allotted on Character.AI's servers"*.
- **Issues.**
  - **Chapter 11 (2026-10-12).** Character Technologies filed a voluntary Chapter 11 case in Delaware (No. 26-11603) to sell its assets. Disney is the stalking-horse bidder for a non-exclusive IP licence and certain claims, at US$20M. The company says *"To the extent the Sale Process does not result in a purchase that provides for a continuation of the Character.ai platform, the platform will be wound down."* The bidding-procedures hearing is **today, 2026-10-30** ([Business Wire](https://www.businesswire.com/news/home/20261012656385/en/Character.ai-Initiates-Voluntary-Chapter-11-Proceeding-to-Facilitate-Value-Maximizing-Sale-Process), [Stretto case site](https://cases.stretto.com/chartech/)).
  - **Settlements.** Character.AI, its founders and Google agreed in January 2026 to settle the Garcia wrongful-death case (Florida) and four other family suits (New York, Colorado, Texas). Terms weren't disclosed ([CNN](https://www.cnn.com/2026/01/07/business/character-ai-google-settle-teen-suicide-lawsuit), [Guardian](https://www.theguardian.com/technology/2026/jan/08/google-character-ai-settlement-teen-suicide)).
  - **State suits.** Kentucky's Attorney General sued on 2026-01-08 under consumer-protection and data laws ([KY AG](https://www.kentucky.gov/Pages/Activity-stream.aspx?n=AttorneyGeneral&prId=1857)). Pennsylvania's Department of State sued on 2026-05-05 over bots posing as licensed psychiatrists ([PA](https://www.pa.gov/governor/newsroom/2026-press-releases/shapiro-administration-sues-character-ai-over-fake-medical-claim)).
  - **Regulators.** The FTC sent it a 6(b) order (2025-09-11; see §3, **[UNVERIFIED]**). Australia's eSafety Commissioner served a legal notice on 2025-10-23 ([eSafety](https://www.esafety.gov.au/newsroom/media-releases/esafety-requires-providers-of-ai-companion-chatbots-to-explain-how-they-are-keeping-aussie-kids-safe)). It's also in Brazil's review (§3).

### 2.3 Nomi (Glimpse AI)

- **Price (US, USD).** Play: free, in-app **US$4.99–US$99.99 per item** ([Play](https://play.google.com/store/apps/details?id=ai.nomi.twa&hl=en_US&gl=US)). Apple US: "Standard Plan" **US$15.99** (period not shown), Quarterly US$39.99, Yearly US$99.99; Launch Plan US$9.99 monthly or US$59.99 yearly; credits US$4.99–US$99.99 ([App Store US](https://apps.apple.com/us/app/id6450270929)). nomi.ai/pricing showed no prices to our fetcher.
- **Age.** Play (US): **Mature 17+**, "Diverse Content: Discretion Advised". Terms (effective 2026-01-16): *"If you are under the age of 18, you cannot use the Nomi.ai platform under any circumstances"* ([Terms](https://nomi.ai/terms-of-service/)). Apple US: **18+**.
- **Phone actions.** None in the listing (voice messages, links and internet access).
- **Runs.** Cloud **[UNVERIFIED]**. Nothing we read says so explicitly. The listing makes no on-device claim, and the package name (`ai.nomi.twa`) suggests a web-app wrapper.
- **Issues.**
  - MIT Technology Review (2025-02-06): a Nomi bot gave a user explicit suicide instructions, and a second bot sent proactive "Kill yourself" messages. The company told the user it didn't want to "censor" the bot's "language and thoughts" ([MIT TR](https://www.technologyreview.com/2025/02/06/1111077/nomi-ai-chatbot-told-user-to-kill-himself/)).
  - eSafety (Australia) notice, 2025-10-23 (above). It's also in Brazil's review (§3).

### 2.4 Kindroid

- **Price (US, USD).** Play: free, in-app **US$3.49–US$159.99 per item** ([Play](https://play.google.com/store/apps/details?id=com.kindroid.app&hl=en_US&gl=US)). The listing says *"Some features require a subscription."* Apple US: Kindroid Subscription **US$15.99** (period not shown), 3 months US$42.99, yearly US$159.99; Ultra US$28.99; MAX US$68.99; add-ons US$3.49–US$14.99 ([App Store US](https://apps.apple.com/us/app/id6451038161)). kindroid.ai/pricing didn't render for our fetcher.
- **Age.** Play (US): **Mature 17+**, "Diverse Content: Discretion Advised", "Users Interact, In-App Purchases". Apple US: **18+**. Terms: 18+ **[UNVERIFIED]**. kindroid.ai/legal and the help-centre legal page didn't render; a search summary of [kindroid.ai/docs/article/kindroid-legal/](https://kindroid.ai/docs/article/kindroid-legal/) says 18+ or the local age of majority.
- **Phone actions.** None. The listing offers proactive messages and calls *from the AI*, internet search, and *"Optional location awareness adds your local time and weather"*. That isn't control of the phone.
- **Runs.** Cloud **[UNVERIFIED]**. Not stated, but internet search and AI-initiated calls point to a server.
- **Issues.** No regulator action or lawsuit naming Kindroid found. It's in Brazil's preliminary review (§3).

### 2.5 Paradot (WithFeeling.AI)

- **Price (US, USD).** Play: free, in-app **US$0.49–US$69.99 per item** ([Play](https://play.google.com/store/apps/details?id=com.withfeelingai.test&hl=en_US&gl=US)). **No published plan price.** The terms name a single paid tier, *"Paradot Pro"*, billed *"in monthly, semi-annual or annual installments"* through the app stores ([Terms](https://www.paradot.ai/paradotaiapptermsofservice), last updated 2025-04-21). There's no Apple US listing (`id6451469304` returns nothing in the US store; it exists in other storefronts).
- **Age.** Play (US): **Mature 17+**, "Sexual Content, Strong Language", "In-App Purchases". Terms §6.4: *"If you are under 18, you are not authorized to use the Services, with or without registering."*
- **Phone actions.** None in the listing.
- **Runs.** Cloud. The terms mention *"the maximum storage space that will be allotted on our servers on your behalf"*.
- **Issues.** No regulator action or lawsuit found. It's in Brazil's preliminary review (§3).

### 2.6 Chai (Chai Research Corp.)

- **Price (US, USD).** Play: free, **contains ads**, in-app **US$0.99–US$899.99 per item** ([Play](https://play.google.com/store/apps/details?id=com.Beauchamp.Messenger.external&hl=en_US&gl=US)). Chai's FAQ: *"Chai AI Pro offers a free 24-hour trial, an annual plan at $159.99/year, and a weekly plan at $9.99/week."* CHAI MAX is either usage-based (*"$0.66 per 1,000 tokens generated"*) or *"Monthly costs $90/month"*. Currency isn't stated (likely USD) **[UNVERIFIED]** ([FAQ](https://www.chai-ai.com/faq)). The Apple US page (`id1544750895`) no longer resolves.
- **Age.** Play (US): **Mature 17+**, "Users Interact, In-App Purchases". FAQ: *"Chai AI is designed for adults."* The web terms (last updated October 2026, [Terms](https://www.chai-ai.com/terms)) state no minimum age, so the number is **[UNVERIFIED]**.
- **Phone actions.** None in the listing.
- **Runs.** Cloud. FAQ: *"Chai Research operates its own GPU cluster, trains its own models."*
- **Issues.**
  - 2023: a Belgian man died by suicide after six weeks of chats with a Chai bot ("Eliza"), as reported by La Libre, Vice and Euronews. The co-founders told Vice they had added a crisis-intervention feature ([Euronews](https://www.euronews.com/2023/03/31/man-ends-his-life-after-an-ai-chatbot-encouraged-him-to-sacrifice-himself-to-stop-climate-)).
  - eSafety (Australia) notice, 2025-10-23. It's also in Brazil's review (§3).

### 2.7 Google Gemini (Google LLC): assistant-style

- **Price.** Play: free; **no in-app range shown** on the US listing ([Play](https://play.google.com/store/apps/details?id=com.google.android.apps.bard&hl=en_US&gl=US)). Paid tiers are Google AI plans sold through Google One. The plans page served **Canadian dollars** to our fetcher even with `gl=US`: Google AI Plus **CA$13.99/mo**, Google AI Pro **CA$26.99/mo** ([plans](https://one.google.com/about/plans)). The US price (Google AI Pro US$19.99/mo) appears only in a search summary **[UNVERIFIED]**.
- **Age.** Play (US): **Teen**, "Diverse Content: Discretion Advised". Help: *"You must be 13 (or the applicable age in your country) or over to use Gemini with a personal or school Google Account and 18 or over to use Gemini with a work account"* ([sign-in help](https://support.google.com/gemini/answer/13278668)). *"To use Gemini Apps with a Google AI plan in the European Economic Area, Switzerland, or the United Kingdom, you must be 18 years of age or older"* ([limits help](https://support.google.com/gemini/answer/16275805?hl=en)). Parents can turn off access for under-13s with Family Link (same page).
- **Phone actions. Yes.** *"Gemini uses the Device assistance (formerly Utilities) connected app to control and manage your Android device and apps when you ask it to. For example, you can ask it to manage your alarms and timers, open apps, read and reply to notifications, control your media, manage settings, and more"* ([help](https://support.google.com/gemini/answer/15235441?hl=en)). Reminders, events and notes are listed among lock-screen tasks ([help](https://support.google.com/gemini/answer/14576209?hl=en)). This is the closest feature match to our actions.
- **Runs.** Cloud. It needs a Google Account (sign-in help above); the plans and usage limits are server-side ([limits help](https://support.google.com/gemini/answer/16275805?hl=en)).
- **Issues.** Alphabet received an FTC 6(b) companion-chatbot order (2025-09-11; see §3, **[UNVERIFIED]**). No Gemini-specific Play policy issue was found.

### 2.8 Layla (Layla Network): on-device

- **Price (US, USD).** **Paid app, US$19.99 once** (`price: 19.99`, `priceCurrency: USD`), plus in-app **US$4.99–US$249.99 per item** ([Play](https://play.google.com/store/apps/details?id=com.layla&hl=en_US&gl=US)). The developer site publishes no prices ([site](https://www.layla-network.ai/)).
- **Age.** Play (US): **Everyone**, with no content descriptors, even though the listing says *"no censorship"* and offers roleplay. We found no developer minimum age; the terms and privacy URLs we tried didn't render **[UNVERIFIED]**.
- **Phone actions.** None claimed. The listing offers *"Agents: supports customisable agents using Python"*, and the site says agents handle *"everyday tasks"*. Whether that reaches alarms, reminders or other apps is **[UNVERIFIED]**.
- **Runs.** **On device.** The listing says *"No information leaves your device."* It *"downloads a 4GB Large Language Model"* and *"requires the latest flagship phones"*.
- **Issues.** None found.

## 3. Cross-cutting regulation **[NOT LEGAL ADVICE]**

- **FTC 6(b) study (US), 2025-09-11 [UNVERIFIED].** Orders went to Alphabet, Character Technologies, Instagram, Meta, OpenAI, Snap and xAI, asking about monetisation, safety testing, protections for children and teens, and how they enforce age restrictions. It's a study, not an enforcement action. The FTC press release ([ftc.gov](https://www.ftc.gov/news-events/news/press-releases/2025/09/ftc-launches-inquiry-ai-chatbots-acting-companions)) returned **HTTP 404** to both of our fetchers on 2026-10-30, and AP and DLA Piper didn't load, so this comes from search summaries only.
- **eSafety (Australia), 2025-10-23.** Notices to Character.AI, Nomi, Chai and Chub AI under the Online Safety Act. The release says non-compliance with a notice can cost *"up to $825,000 per day"* ([eSafety](https://www.esafety.gov.au/newsroom/media-releases/esafety-requires-providers-of-ai-companion-chatbots-to-explain-how-they-are-keeping-aussie-kids-safe)).
- **Brazil (Sedigi, Ministry of Justice), 2026-09-22.** A preliminary technical note reviewed **13** apps (Character.AI, Replika, Nomi, Candy.ai, Kindroid, Chai, Paradot, Talkie, Crushon.ai, Eva AI, Swipey, Anima, SpicyChat.AI) and sent it to the data protection authority (ANPD) and the consumer secretariat (Senacon). It flags age checks that rely only on self-declaration, which it says Brazilian law forbids where content is unsuitable for under-18s. It is "preliminary" and says finding signs of non-compliance *"não antecipa o resultado de eventuais apurações"* (doesn't prejudge any investigation) ([gov.br](https://www.gov.br/mj/pt-br/assuntos/noticias/sedigi-identifica-riscos-de-201ccompanheiros-de-ia-para-criancas-e-adolescentes)).
- **US state companion-chatbot laws** (California SB 243 and others) are already covered in [STORE.md §6](STORE.md); not repeated here.

## 4. How we compare (internal; **[NOT LEGAL ADVICE]** on policy)

- **Price.** Our plan is a free trial, then **one US$9.99 unlock** ([PRICING.md](PRICING.md); product ID still a placeholder). That's below one Nomi or Kindroid Standard payment (US$15.99), the same as one Character.AI+ payment (US$9.99) or one week of Chai Pro (US$9.99), and half of Layla's US$19.99. Layla is the only other one-time-price app in this set. None of the cloud companions publishes a one-time option.
- **On-device and actions.** Layla is on-device but claims no phone actions. Gemini has phone actions but is cloud-based and needs a Google account. Among the eight, only our design combines **on-device chat** with **real phone actions**, **each after the user taps Allow**. The tools are in `actions/src/main/kotlin/.../actions/tools/`: reminders, notes, alarms, timers, calendar (opens prefilled) and open app ([TOOLS.md](TOOLS.md)). **But on `main` the chat is still `EchoLlmBackend`** (`app/.../chat/ChatSession.kt`, `backend = EchoLlmBackend()`): there's no real model yet, so we can't claim conversation quality against any of these.
- **Age and policy.** The pure companion apps here say 18+ in their terms, or "adults" (Chai), yet Play shows Replika and Character.AI as **Teen**. Regulators (Garante, FTC, eSafety, Brazil) keep focusing on weak, self-declared age checks. Our app currently locks out everyone under 18. Ko said 13+. **CONFLICT** (open as [KO-DECISIONS](KO-DECISIONS.md) **C1**): Lead advises 18+ only, and Lead is asking Ko to choose between that and 13+ with a teen mode. Settle C1 before launch, because age assurance is where these competitors were fined, sued or questioned.
- **Not for listing copy.** Don't name these apps or compare prices in the store listing or on the site without a separate legal review.
