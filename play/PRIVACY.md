# PokeCollect privacy policy

*Last updated: 3 December 2026*

PokeCollect is a free app for keeping track of a Pokémon card collection. I'm Kevin Desai, and I
made it. This policy covers the PokeCollect app for Android, as distributed on Google Play, and
for iPhone, as distributed on the App Store. The sections up to "Deleting your data" describe the
Android app; [On iPhone](#on-iphone) covers what's different there.

## The short version

PokeCollect collects no data and shares no data, on Android and on iPhone.

Your collection, your questions and your voice stay on your phone. The one thing the app fetches
from the internet is pictures of cards, from TCGdex's image server (see [Card images](#card-images)).
There are no accounts, no ads, no analytics and no crash reporting. I never receive anything from
the app.

## What stays on your phone

- **Your collection.** The sets you track and the cards you tick, down to the version (a reverse
  holo, say), are saved in a small database in the app's private storage on your phone. Nobody else
  can see it, me included.
- **Your questions.** When you ask something like "Which Gen 3 cards am I still missing?", an AI
  model on your phone turns the question into a search of that database. The question isn't sent
  anywhere, and the app keeps no history of what you asked.
- **Card data.** Pokémon names, numbers, generations and types, and the card list of every set the
  app covers, are built into the app.

## Card images

When you open a set or a card, PokeCollect downloads the pictures of those cards from TCGdex's image
server (`assets.tcgdex.net`). TCGdex is an open-source database of Pokémon cards; the app's card
lists come from it too.

- Each picture is an ordinary web request, over HTTPS, for one image file. The request names the
  card picture it wants and nothing else: not your collection, not whether you have the card, not
  your questions.
- Like any web server, TCGdex's server sees your phone's IP address and when the request was made,
  and so which card pictures were downloaded. I don't run that server and receive nothing from it.
- Pictures are kept in the app's cache on your phone (up to 128 MB), so a card you've already seen
  doesn't download again. Your phone can clear that cache whenever it needs the space.
- Without a connection, the rest of the app works the same, and cards show their number instead of
  a picture.

## The microphone

PokeCollect asks for the microphone (the `RECORD_AUDIO` permission) for one thing: voice input.
You tap the mic, then say a question or the cards you just got.

- The app listens only after you tap the mic, and stops when you tap stop.
- Your speech is turned into text by Android's own speech recognizer, in its on-device mode. The
  audio never leaves your phone. The app doesn't record or keep audio, and doesn't keep the text.
- If your phone doesn't have the on-device English speech model yet, the app asks Android to
  download it. Android's speech service does that download, not PokeCollect.
- You can say no to the microphone. You can type everything instead.

## The AI model

The Ask feature uses Gemma 3 1B, an AI model made by Google, and it runs entirely on your phone.

Google Play delivers the model as part of the app (a 584 MB "AI pack") the first time you open
Ask. That download is between your phone and Google Play, just like installing or updating an app,
and Google's own privacy policy covers it. PokeCollect itself takes no part in that download.

## Permissions

- **Internet** (`INTERNET`): card pictures, as described under [Card images](#card-images).
  Nothing else in the app uses it.
- **Microphone** (`RECORD_AUDIO`): voice input, as described above.
- **Google Play's model delivery.** Google's Play delivery and WorkManager libraries, which
  unpack the model after Google Play downloads it, add these: run a foreground service for data
  sync (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`), view network connections
  (`ACCESS_NETWORK_STATE`, to tell whether you're on Wi-Fi), keep the phone awake while unpacking
  (`WAKE_LOCK`), and resume after a restart (`RECEIVE_BOOT_COMPLETED`).

That's the full list. The app has no advertising ID permission.

## Backups

If you have Android backup turned on for your Google account, Android may include your
collection database and your light/dark setting in that backup, and nothing else from the app. The same goes for moving to a
new phone with a device-to-device transfer. Google runs that backup under your backup settings. I
never see it.

## Deleting your data

Uninstall PokeCollect and your collection is deleted from the phone, along with the cached card
pictures. To wipe it without
uninstalling, go to your phone's Settings, then Apps, then PokeCollect, then Storage, and clear
storage. If Android backed it up, you can delete that backup in your Google account's backup
settings.

I don't hold any of your data, so there's nothing to delete on my side.

## On iPhone

The iPhone app works the same way: your collection, your questions and your voice stay on your
iPhone, card pictures come from TCGdex's image server as on Android, and the app collects nothing. The differences:

- **The AI model is Apple's.** Questions are understood by Apple's on-device foundation model,
  part of Apple Intelligence. It comes with iOS, so PokeCollect downloads nothing, and the model
  runs on your iPhone. If your iPhone doesn't have Apple Intelligence, questions are switched off
  and nothing is sent anywhere instead.
- **Speech recognition is Apple's.** iOS asks you for the microphone and for speech recognition.
  The app asks Apple's speech recognizer to work on the device only, so your audio stays on your
  iPhone. iOS's own permission prompt is the same for every app and mentions sending audio to
  Apple; PokeCollect doesn't use that. The app doesn't record or keep audio, and doesn't keep the
  text.
- **Backups.** If iCloud Backup is on, iOS may include your collection database in your iPhone's
  backup, under your iCloud settings. I never see it.
- **Deleting your data.** Delete the app and your collection goes with it. To remove it from a
  backup, use your iCloud backup settings.

## Children

PokeCollect is made for adult collectors. It isn't directed at children, and it collects no data
from anyone, children included.

## Changes

If this policy changes, I'll update this page and the date at the top.

## Contact

Questions about this policy: kevindesai777@gmail.com
