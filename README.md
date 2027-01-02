<div align="center">

<img src="docs/gambar/logo.svg" alt="Receh logo: three banknotes in purple, blue and red" width="112">

# Receh

**A money tracker that looks like the money in your wallet.**

*Receh* is Indonesian for small change, the kind that disappears without you noticing.

[Bahasa Indonesia](README.id.md) · [Download](../../releases/latest) · [Technical notes](docs/CATATAN-TEKNIS.md)

<img src="docs/gambar/sampul.webp" alt="The Receh home screen in the light, AMOLED black and custom green themes" width="760">

</div>

Every entry takes the colour of a rupiah banknote. Red is Rp 100,000, blue is Rp 50,000, green is Rp 20,000. Scroll through a month and you can see where the big notes went before you read a single number.

## No internet permission

Receh can't send your data anywhere, because it never asks Android for internet access. There is no account to create, no ads and no tracking. Your entries live in one file on your phone, and you decide where the backup goes.

The one thing that can reach the internet is your voice, and only if you use voice entry, explained below.

## Add entries by voice

Tap **+** to fill in an entry yourself, hold **+** to speak. You can say several at once:

> coffee 18 thousand with cash, parking 2 thousand

Receh splits that into two entries with the amount and wallet filled in, and guesses the category from your earlier entries. Nothing is saved until you check it, and when you correct a name, Receh remembers it for next time. Can't talk right now? Type the same sentence. Voice entry understands Indonesian and English.

<p align="center"><img src="docs/gambar/suara.webp" alt="One spoken sentence split into three entries, waiting to be checked before saving" width="260"></p>

The listening is done by your phone's own speech app, usually Google's, and it may send the audio to its servers. Receh only gets the text back. If you don't use this feature, nothing is recorded.

## Paying for friends

You pay 75,000 for three people. Tap the people icon, add Andi and Budi, and only your own 25,000 counts as spending. The other 50,000 stays on the home screen until they pay you back, then goes into whichever wallet they sent it to.

<p align="center"><img src="docs/gambar/talangan-catat.webp" alt="Entry form with 75,000 paid, 50,000 of it lent to Andi and Budi" width="230">&nbsp;&nbsp;&nbsp;<img src="docs/gambar/talangan.webp" alt="Home screen card showing Andi and Budi owe 50,000" width="230"></p>

If a friend pays part of it, the rest stays on the list. If you entered the wrong amount, tap it and change the number. If it turns out to be your treat, make it your own expense.

## Holding money for others

Friends or family leave money with you and ask you to buy things? Record it as a deposit, from the Balance screen or from the income form. It's part of your wallet balance but not your income, and the Balance screen shows how much is yours and how much is theirs.

When you buy something for them, it comes out of their deposit and doesn't count as your spending. This also happens when you add them under **Friends** on a shared purchase. If the deposit isn't enough, the rest is recorded as money they owe you. You can also return what's left.

## What did that trip cost?

A train ticket, dinner and souvenirs land in three different categories. Tap the tag icon in the Note row, give them all the same tag, and Stats adds them up. You can rename, merge and reorder tags under **More > Manage tags**.

<p align="center"><img src="docs/gambar/tag-catat.webp" alt="Entry form for a 75,000 train ticket with the tag Jogja trip" width="230">&nbsp;&nbsp;&nbsp;<img src="docs/gambar/tag.webp" alt="The Jogja trip tag: 238,000 in total, split over four categories" width="230"></p>

## Lock it with a PIN

Turn it on under **More > App lock**. Each digit drops a banknote, and a fingerprint or face works too if your phone supports it. Receh asks again after 30 seconds away.

<p align="center"><img src="docs/gambar/kunci.webp" alt="Lock screen with three of the four PIN digits filled in as banknotes" width="230"></p>

The lock covers Receh's screen only, so backup files can still be opened. Forgot the PIN? Your phone's screen lock can remove it.

## What it looks like

| Add an entry | Calendar | Stats |
|:---:|:---:|:---:|
| <img src="docs/gambar/catat.webp" alt="Entry form with banknote buttons" width="230"> | <img src="docs/gambar/kalender.webp" alt="Calendar with each day coloured by spending" width="230"> | <img src="docs/gambar/statistik.webp" alt="Spending by category" width="230"> |
| Type the amount, or tap banknotes to add them up. | Each day is coloured by how much you spent. | See which category eats the most. |

| Balance | Missed days | Your own colour |
|:---:|:---:|:---:|
| <img src="docs/gambar/saldo.webp" alt="Wallet balances in the light theme" width="230"> | <img src="docs/gambar/terlewat.webp" alt="Two days without entries, with buttons to add them, mark them as nothing spent, or as a holiday" width="230"> | <img src="docs/gambar/warna.webp" alt="Custom colour sheet with the random daily option" width="230"> |
| Cash and savings kept apart. Wrong balance? Adjust it. | Forgot a day? Fill it in, or say nothing was spent. | Pick a colour, or let it change every day. |

## What it can do

- **Learns from you.** Suggestions come only from what you've recorded, so there are none on day one.
- **Holiday mode.** Those days don't drag down your daily average, and reminders stay quiet.
- **Missed days** show up when you open Receh: add an entry, say nothing was spent, or mark a holiday. Missed just one entry? Tap that day in the list.
- **Recurring entries** for rent, subscriptions and anything else that comes back.
- **Up to five accounts**, each with its own entries, wallets and balance.
- **Subcategories** when you want more detail, like Drinks under Food. They're optional, and Stats shows the split.
- **Balance trend**: your balance day by day, and which months you saved or overspent.
- **Hide amounts** with the eye icon in Balance. It covers every screen and notification, and an amount only shows when you open its entry.
- **Similar entries**: open an entry to see how often you record the same thing and what it usually costs.
- **Search and filter** by wallet, category, tag, period or amount.
- **Calculator** in the entry form, to add, subtract, multiply and divide.
- **Photos** of receipts, stored with the entry and included in backups.
- **Undo** after saving, editing or deleting an entry.
- **Automatic backup** to one file in `Download/Receh`, if you turn it on. You can also back up by hand, restore, and export CSV for spreadsheets.
- **Themes:** AMOLED black by default, plus teal, midnight blue, wine, light and your own.
- **Liquid glass** on the bottom menu and add button. Choose clear, frosted or off.
- **English and Indonesian**, following your phone.

The APK is about 3 MB.

## Coming from Money Manager?

Receh reads Money Manager backups (`.sqlite`), and the entry form follows the same order, so your habits carry over. Go to **More > Move from Money Manager**. You can import the same file again without creating duplicates.

Only income, expenses and balance adjustments in rupiah are imported. Anything skipped is counted and shown to you.

## Install

1. Download the APK from [Releases](../../releases/latest).
2. Open it on your phone and allow the install when Android asks.

You need Android 12 or newer. Receh works in rupiah only.

## Build it yourself

You need JDK 17 or newer and the Android SDK (platform 37).

```
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

The debug build installs next to the real app with separate data. Code comments and the [technical notes](docs/CATATAN-TEKNIS.md) are in Indonesian.

## Licence

Receh is free software under the [GPL-3.0](LICENSE). It also includes:

- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant (Apache 2.0), as adapted by [Artefact](https://github.com/ArtefactApp/Artefact), in `backdrop/`
- [Fluent Emoji](https://github.com/microsoft/fluentui-emoji) by Microsoft and [Phosphor Icons](https://phosphoricons.com) (MIT)
- The Anybody and Onest typefaces (SIL OFL 1.1)

Their licences are in `lisensi/` and `backdrop/LICENSE`. Receh is not affiliated with Money Manager or its makers. The entries in the screenshots are made up.
