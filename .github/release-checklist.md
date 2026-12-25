### On the test phone (OnePlus 11 5G) before `release.py final`

Install from the Chromebook: download the APK from this pre-release, then `115g install <apk>`.
If the install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, an older build with another
signing key is installed: `115g run pm uninstall com.mananpatel.voicebridge`, then install again.

- [ ] Settings → Apps → VoiceBridge shows the version of this tag (without `-rc.N`).
- [ ] Allow the microphone. Tap **ગુજરાતી બોલો**, say a sentence, tap **Stop**: the Gujarati text and
      the English translation appear, and the phone speaks the English. This also proves the API
      key's Android restriction accepts this release build (the error would say "blocked").
- [ ] Tap **Speak English**, say a sentence, tap **Stop**: the Gujarati translation appears and is
      spoken. If a card says there is no Gujarati voice: **Get voices**, install it, **Speak again**.
- [ ] Let the child say a sentence in English: the text is close to what they said.
- [ ] **Play recording**: you hear the last speaker clearly.
- [ ] Type "Good night" in the text field, then **Translate to Gujarati**.
- [ ] Say a few Amdavadi phrases (કીટલી, લપ, હેંડ ને): they come out right most of the time. Note
      each translation that is wrong or odd.
- [ ] Turn Wi-Fi and mobile data off and record a sentence: a clear error card, no crash. Turn the
      network on and tap **Try again**: the same sentence is translated.
