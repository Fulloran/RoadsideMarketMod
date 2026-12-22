# Roadside Market

A balanced survival economy mod for **Minecraft 26.3** (Fabric). It adds a Roadside Mini-Mall generated in your world, cash coins, a catalog with daily deals, mobile suppliers, parcel delivery orders and a guard-protected market zone.

## Features

- **Roadside Mini-Mall** — a pre-built market structure that generates in the overworld. On first join you are brought to the market and the world spawn is moved there.
- **Cash economy** — Market Coins (`1 emerald = 12 coins`, `1 gold ingot = 8 coins`), a Coin Wallet and a VIP Market Card (`-5%` on purchases, faster delivery).
- **Catalogue UI** — modern paged store with categories, light/dark theme, item detail popup with quantity picker and a shopping cart.
- **Daily deals** — every in-game day the market picks a discounted item (`-30%`) and a boosted buyback item (`+50%`).
- **Orders & delivery** — order goods by phone or at the Order Terminal; they arrive after a delay (2 days, 1 day with VIP card) in your Parcel Delivery Mailbox.
- **Phone orders only** — the Market Phone opens the catalog remotely, but only for placing orders.
- **Modded items** — items from other installed mods are automatically added to the catalogue (can be disabled in config).
- **Security zone** — market guards protect the mall; killing one wakes The Warden.
- **Mobile Supplier** — an NPC that periodically arrives near the market with the All-in-One Catalog.
- **144 languages** — UI and messages are localized for every language Minecraft ships with.
- **Config file** — `config/roadside_market.json` (created on first launch).

## Requirements

- Minecraft **26.3**
- Fabric Loader **0.20.1+**
- Fabric API
- Java **25+**

## Installation

1. Install Fabric Loader for Minecraft 26.3.
2. Put `fabric-api` and `roadside-market-1.0.0.jar` into `.minecraft/mods`.
3. Launch the game. The config file is created at `config/roadside_market.json`.

## Items & Crafting

| Item / Block | Recipe |
| --- | --- |
| Market Coin (x12) | 1 Emerald (shapeless) |
| Market Coin (x8) | 1 Gold Ingot (shapeless) |
| Coin Wallet | Leather / Gold Ingot / Iron Ingot (`LGL / LIL / LLL`) |
| VIP Market Card | Lapis Lazuli, Gold Ingot, Market Coins (`LGL / CCC / LCL`) |
| Market Phone | Iron Ingots, Glass Pane, Redstone, VIP Market Card (`IGI / IRI / ICI`) |
| Order & Checkout Terminal | Iron Ingots, Glass Pane, Redstone, Market Coin (`IGI / RCR / III`) |
| Parcel Delivery Mailbox | Iron Ingots, Blue Dye, Chest (`IBI / ICI / I I`, spaces = empty) |
| All-in-One Catalog | Book, Gold Ingot, Redstone (` G / GBG / R`, spaces = empty) — opens the catalog anywhere |

The Coin Wallet stores coins and withdraws them as items, the All-in-One Catalog lets you browse the catalogue remotely, and the Market Phone adds remote ordering with mailbox delivery.

## Configuration

`config/roadside_market.json` is generated on first launch with these keys (defaults shown):

| Key | Default | Description |
| --- | --- | --- |
| `teleportToMarketOnFirstJoin` | `true` | Bring a new player to the market on first join. |
| `overrideWorldSpawn` | `true` | Move the world spawn point into the market on first join. |
| `buyPriceMultiplier` | `1.0` | Global multiplier for all buy prices. |
| `sellPriceMultiplier` | `1.0` | Global multiplier for all sell prices. |
| `dailyDealDiscount` | `0.70` | Price factor for the daily deal item. |
| `vipDiscount` | `0.95` | Price factor for VIP card holders. |
| `dailySurplusBonus` | `1.50` | Buyback factor for the daily surplus item. |
| `deliveryDelayDays` | `2` | Days until a phone/terminal order is ready. |
| `vipDeliveryDelayDays` | `1` | Days until an order is ready for VIP card holders. |
| `rareCooldownMultiplier` | `1.0` | Scales personal cooldowns on rare goods (`0` disables them). |
| `includeModdedItems` | `true` | Add items from other installed mods to the catalog. |
| `excludedModNamespaces` | `[]` | Mod namespaces to exclude from the catalog, e.g. `["create", "botania"]`. |
| `showSupportButton` | `true` | Show the Support button in the catalogue header. |
| `supportUrl` | `""` | Link opened by the Support button (`http://` or `https://`). Empty hides the button. |

## Known limits

- In multiplayer the client and server build the catalogue from their own item registries; modded item lists can differ if installed mods differ.
- Price multipliers set on a dedicated server are applied on the server for transactions; the client display uses the same config file only in single-player.

## Support

If you enjoy the mod and want to support development, set `supportUrl` in the config to your donation page and the Support button will appear in the catalogue header.

## License

MIT — see [LICENSE](LICENSE).

## Русский (кратко)

Мод «Придорожный маркет» для Minecraft 26.3 (Fabric): рынок в мире, монеты, каталог с ежедневными скидками, заказы с доставкой в почтовый ящик, телефон, VIP-карта, охраняемая зона, мобильный поставщик и 144 языка интерфейса. Настройки — в `config/roadside_market.json` (цены, задержка доставки, кулдауны, модовые предметы, ссылка на поддержку).
