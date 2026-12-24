# PokeCollect privacy policy

*Last updated: 24 December 2026*

PokeCollect is a free app for keeping track of a Pokémon card collection. I'm Kevin Desai, and I
made it. This policy covers the PokeCollect app for Android, as distributed on Google Play, and
for iPhone, as distributed on the App Store. The sections up to "Deleting your data" describe the
Android app; [On iPhone](#on-iphone) covers what's different there.

## The short version

Your collection, your questions and your voice stay on your phone. The app uses the internet for
two things:

- **Card pictures,** from TCGdex's image server (see [Card images](#card-images)).
- **Usage stats:** anonymous counts of what gets used, like how often Ask is used and whether it
  understood the question, sent to PostHog (see [Usage stats](#usage-stats)). They never include
  your cards, your collection, what you typed or what you said. You can switch them off in the
  app: About, then "Share usage stats".

There are no accounts, no ads and no crash reporting. The usage stats are the only thing I receive
from the app.

## What stays on your phone

- **Your collection.** The sets and illustrators you track and the cards you tick, down to the version (a reverse
  holo, say), are saved in a small database in the app's private storage on your phone. Nobody else
  can see it, me included.
- **Your questions.** When you ask something like "Which Gen 3 cards am I still missing?", an AI
  model on your phone turns the question into a search of that database. The question isn't sent
  anywhere (usage stats only count that a question was asked), and the app keeps no history of
  what you asked.
- **Card data.** Pokémon names, numbers, generations and types, and the card list of every set the
  app covers with each card's illustrator, are built into the app.

## Card images

When you open a set or a card, PokeCollect downloads the pictures of those cards from TCGdex's image
server (`assets.tcgdex.net`). When that server fails, the app asks one of TCGdex's regional image
servers for the same picture (`assets.eu-west.tcgdex.net`, then `assets.as-south.tcgdex.net`).
TCGdex is an open-source database of Pokémon cards; the app's card lists come from it too.

- Each picture is an ordinary web request, over HTTPS, for one image file. The request names the
  card picture it wants and nothing else: not your collection, not whether you have the card, not
  your questions.
- Like any web server, TCGdex's server sees your phone's IP address and when the request was made,
  and so which card pictures were downloaded. I don't run that server and receive nothing from it.
- Pictures are kept in the app's cache on your phone (up to 128 MB), so a card you've already seen
  doesn't download again. Your phone can clear that cache whenever it needs the space.
- Without a connection, the rest of the app works the same, and cards show their number instead of
  a picture.

## Usage stats

To see which parts of the app get used and where they go wrong, the app sends short usage events to
PostHog, an analytics service, on its US servers (`us.i.posthog.com`). I read them in PostHog's
dashboard.

**What an event says.** Each one is a fixed name with a few fixed values or counts:

- the app was installed, updated, opened or put in the background;
- a challenge was started or completed: the Dex Challenge, a set (by its set code, like
  `sv08.5`) or an illustrator (by the app's ID for them, like `yuka-morii`), and at which level; for
  a set or an illustrator that was started, how many editions (1st Edition, Shadowless), which rarity
  groups (like secret rares) and, for an illustrator, how many kinds of set (promos, McDonald's) it
  leaves out; for one that was completed, whether a bulk tick completed it;
- a set's or illustrator's level or switches were changed: the level before and after, how many
  pattern reverses, editions, subsets or kinds of set it now leaves out, and which rarity groups;
- the "Set includes" switches ("Includes" for an illustrator) were opened while choosing a level: the
  set code or illustrator ID, the level, and whether you were already tracking it;
- in a set or an illustrator's cards, the list or binder view was switched, or a card's page was
  opened (from the list or the binder, never which card), with the set code or illustrator ID and
  the level;
- a set or an illustrator was previewed before tracking: its set code or illustrator ID, how many
  cards' pages were opened (never which cards), and whether it was put in another order;
- the back-to-top button was tapped: in the Dex Challenge, or in a set's or illustrator's list,
  binder or preview (with the set code or illustrator ID);
- card pictures couldn't load: because the image server was down or the phone was offline (never
  which cards or sets), or a backup image server sent them instead, and how the main one failed;
- cards were ticked: how many, whether from the list, from an answer, or typed or spoken in Ask,
  and how many of the names you had to fix first;
- ticking a set in bulk: that a set's "Already collecting this set?" card was shown or closed, that
  the bulk tick screen was opened (from that card or the menu), and that it was used or undone, with
  the set code and the level; whether everything still unticked was chosen, and whether that
  completed the set. Beyond that, never which cards or how many;
- a question was asked: typed or spoken, whether it was understood, whether the AI model was
  needed, and how long the answer took;
- card names were heard or typed: how many, how many matched, and how many needed the AI model;
- the AI model's download (Android): asked for, waiting for Wi-Fi or for you to confirm it, done or
  failed, and why it failed (no connection, not enough storage or Google Play not answering, for
  example), or that Google Play answered after all; whether you tapped the button to go ahead, and
  whether you then agreed to Google Play's own question, turned it down, or it couldn't open;
- a challenge's menu was used (Remove from home, Undo, Start fresh): on the Dex Challenge, a set
  or an illustrator (by its set code or illustrator ID, and at which level);
- a setting was changed (light/dark, catch animations).

**What comes with each event.** A random ID the app makes when it's installed, and one for the
current session, so I can count people and visits without knowing who anyone is. It isn't your
advertising ID or any ID from your phone, and it's never linked to your name, email or an account.
Also the phone's make and model, its system version, the app's version, your language and time
zone, the screen size, whether you're on Wi-Fi or mobile data, whether the app came from the app
store, and whether it's running in an emulator.

**What's never sent.** Which cards you have, the names of any cards, the text of your questions,
what you said, and audio. The app is built so these can't be added by accident: every event is a
fixed type that holds only choices from a list, numbers, set codes and illustrator IDs (the
public card catalogue's, never anything you typed).

**Your IP address.** PostHog sees it, as any server does. The app tells PostHog not to work out
your location from it, and the PostHog project is set to throw the address away instead of storing
it.

**Without a connection,** events wait on your phone and go out the next time you're online.

**Switching it off.** Usage stats are on when you install the app. Go to About, then "Share usage
stats", and switch it off: from then on the app records no events, and switching off sends nothing
to say you did. Events recorded before that may still be sent the next time you're online.

When the app starts, PostHog's library also asks PostHog for its settings. That request carries
the app's project key, not anything about you.

PostHog keeps events for up to a year. PostHog's own privacy policy is at
[posthog.com/privacy](https://posthog.com/privacy).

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

- **Internet** (`INTERNET`): card pictures and usage stats, as described under
  [Card images](#card-images) and [Usage stats](#usage-stats). Nothing else in the app uses it.
- **Microphone** (`RECORD_AUDIO`): voice input, as described above.
- **Google Play's model delivery.** Google's Play delivery and WorkManager libraries, which
  unpack the model after Google Play downloads it, add these: run a foreground service for data
  sync (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`), view network connections
  (`ACCESS_NETWORK_STATE`, to tell whether you're on Wi-Fi), keep the phone awake while unpacking
  (`WAKE_LOCK`), and resume after a restart (`RECEIVE_BOOT_COMPLETED`).

That's the full list. The app has no advertising ID permission.

## Backups

If you have Android backup turned on for your Google account, Android may include your
collection database and your settings (light/dark, catch animations, usage stats on or off) in
that backup. Two notes the app keeps for itself go with the settings: whether the AI model is still
on its way, and whether each set's "Already collecting this set?" card was shown, used or closed.
Nothing else from the app is in it: not the usage-stats ID. The same goes for moving to a new phone
with a device-to-device transfer. Google runs that backup under your backup settings. I never see
it.

## Deleting your data

Uninstall PokeCollect and your collection is deleted from the phone, along with the cached card
pictures. To wipe it without
uninstalling, go to your phone's Settings, then Apps, then PokeCollect, then Storage, and clear
storage. If Android backed it up, you can delete that backup in your Google account's backup
settings.

I don't hold your collection or anything you typed or said, so there's nothing of that to delete on
my side. Usage stats carry only the app's random ID, which I can't connect to you, so I can't find
yours to delete them. Uninstalling gives the app a new ID, and PostHog deletes events after a year.

## On iPhone

The iPhone app works the same way: your collection, your questions and your voice stay on your
iPhone, card pictures come from TCGdex's image server as on Android, and usage stats work the same
way, with the same switch. The differences:

- **The AI model is Apple's.** Questions are understood by Apple's on-device foundation model,
  part of Apple Intelligence. It comes with iOS, so PokeCollect downloads nothing, and the model
  runs on your iPhone. If your iPhone doesn't have Apple Intelligence, questions are switched off
  and nothing is sent anywhere instead.
- **Speech recognition is Apple's.** iOS asks you for the microphone and for speech recognition.
  The app asks Apple's speech recognizer to work on the device only, so your audio stays on your
  iPhone. iOS's own permission prompt is the same for every app and mentions sending audio to
  Apple; PokeCollect doesn't use that. The app doesn't record or keep audio, and doesn't keep the
  text.
- **Backups.** If iCloud Backup is on, iOS may include your collection database, your settings and
  the usage-stats ID and any events waiting to be sent in your iPhone's backup, under your iCloud
  settings. I never see it.
- **Deleting your data.** Delete the app and your collection goes with it. To remove it from a
  backup, use your iCloud backup settings.

## Children

PokeCollect is made for adult collectors. It isn't directed at children. The only data it sends
is the anonymous usage stats described above, which say nothing about who is using the app.

## Changes

If this policy changes, I'll update this page and the date at the top.

## Contact

Questions about this policy: kevindesai777@gmail.com
