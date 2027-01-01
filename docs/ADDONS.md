# Add-ons in the Kotlin rewrite

This document records how the PowerPOS-online product-options feature is carried into the offline Kotlin app. The behavioural reference is the PHP implementation in the sibling `PowerPOS-online` project:

- `app/options.php` — schema, requested-option validation, pricing, sale-item snapshots, add-on labels, editor save/deactivation.
- `api/checkout.php` — combination keys, live option lookup, pricing and sale-item storage.
- `api/pending-bills.php` — option ids on held items, validation at hold and resume.
- `tests/product_options_test.php` — dedupe/sort, option limit, tier pricing, labels and free options.

## Data model

```sql
CREATE TABLE product_options (
  id              INTEGER PRIMARY KEY AUTOINCREMENT,
  product_id      INTEGER NOT NULL REFERENCES products(id) ON DELETE CASCADE,
  name            TEXT NOT NULL,
  price           REAL NOT NULL DEFAULT 0,
  sort_order      INTEGER NOT NULL DEFAULT 0,
  active          INTEGER NOT NULL DEFAULT 1,
  created_at      TEXT NOT NULL,
  updated_at      TEXT NOT NULL
);
```

`products` keeps its existing columns. A product’s active add-ons are counted in product queries and loaded into `AppUiState.activeOptions` for the register and product editor.

| Snapshot location | Shape |
|---|---|
| Cart line (`CartLine.options`) | `List<OptionSnapshot(id, name, price)>` |
| Held bill (`pending_bills.items_json`) | `items[].options = [{"id":1,"name":"Extra peanuts","price":10}]` |
| Completed sale (`sale_items.options_json`) | JSON array of the same objects; empty string for an option-less line |
| Receipt text | `+ Extra peanuts +฿10.00` or `+ No egg` for a zero-price choice |

Ids are de-duplicated and sorted for the line key. Prices are rounded half-up to two decimals at each boundary. The option snapshot on a sale line is the source for receipts, reports and history even if the product or its add-on editor changes later.

## Selection and pricing

`CartEngine.selectionKey(productId, optionIds)` produces:

```text
productId:smallestId,nextId,...
```

Two variants of the same product are the same line only when the full key matches. The PHP checkout computes the same key (`$productId . ':' . implode(',', $optionIds)`), so two devices looking at the same sale agree on what “two Pad Thai with extra peanuts” means and keep “Pad Thai with extra peanuts” separate from plain Pad Thai.

`CartLine.unitPrice(tier)`:

```text
round2(product.priceForTier(tier) + round2(sum(selected option prices)))
```

The tier price uses PowerPOS’s fallback rule: Member and VIP fall back to Walk-in when set to 0. The numeric tier values (1 = Walk-in, 2 = Member, 3 = VIP) and database columns are unchanged; only the user-facing labels were renamed. The option total is part of the item price, so it is included before the bill discount, service charge and VAT. `Totals.compute` follows the same order as the online checkout: subtotal − discount, then service charge on the net, then VAT on net + service charge.

## Editor rules

The product editor (`ProductEditorDialog`) shows one row per add-on with a name, extra price and remove button. `OptionRules.normalize` enforces:

- no more than 20 rows per product;
- names required, trimmed, at most 80 characters;
- names unique case-insensitively per product;
- price numeric, finite, ≥ 0 and ≤ 99,999,999.99;
- an existing id must belong to the product and may appear once;
- fully empty new rows are ignored.

On save, existing rows keep their id. Rows still present are updated and set active; rows omitted by the user are set `active=0`, never hard-deleted. New rows are inserted and added to the kept-id set so they are not accidentally deactivated in the same transaction. That last point is covered by `RepositoryIntegrationTest`.

## Register

- A product with no active add-ons is added directly.
- A product with active add-ons opens `AddOnSheet`. The checkbox list shows every active option and its extra price; zero-price options show “Free”.
- The sheet recomputes `unit price with selected add-ons` and the order line total as boxes are ticked.
- Confirming adds a cart line or, if the same combination is already in the cart, increases that line’s quantity.
- “Add-ons” on a cart line reopens the sheet for editing. If the edit makes the combination match another line, the two lines are merged; the edited line’s quantity replaces only its own previous contribution.

## Hold, resume and checkout

`holdBill` validates the cart against active products/options, stores current option names/prices and records the subtotal minus discount. Service charge and VAT remain checkout-time calculations, as in the Java app.

`resumePending` runs in a transaction. It rejects the bill, leaving it in `pending_bills`, if any product is inactive or any stored option id is missing/inactive. On success it deletes the bill only after validation and rebuilds cart lines with the current option names/prices. This mirrors `api/pending-bills.php`’s `resume` branch.

`checkout` is the final authority. It:

1. loads each product again and checks quantity and stock;
2. resolves every option id against active options for that product, throwing a message naming the product on failure;
3. recomputes the unit price from the tier price and live option prices, ignoring stale snapshot prices;
4. sums requested quantity per product across all add-on variants before checking stock and decrementing it, so two lines of the same product cannot overdraw stock;
5. saves `options_json` on `sale_items` and records a stock movement per line.

## Reporting and receipts

- Receipt text is produced from the sale-line snapshots in `ReceiptFormatter`.
- The report query counts items on lines carrying at least one add-on and sums those line totals as **Add-on item revenue** (the label includes base price + add-ons; it is not pure add-on margin).
- The unqualified **Items with add-ons** figure is the quantity sum of those lines.
- Recent receipts show an **Add-ons** marker based on `options_json`.

## Demo data

Fresh databases get 16 add-ons for eight seeded dishes/drinks:

| Product | Add-ons |
|---|---|
| Thai Iced Tea | Extra shot +15, Oat milk +20, Less sweet free |
| Fresh Lime Soda | Less sweet free, Extra lime +5 |
| Pad Thai | Extra peanuts +10, Extra shrimp +40, No egg free |
| Green Curry | Extra spicy free, Add rice +15 |
| Thai Basil Chicken | Fried egg +15, Extra spicy free |
| Pineapple Fried Rice | Fried egg +15, Extra cashews +20 |
| Grilled Pork Neck | Extra dipping sauce +10 |
| Mango Cheesecake | Whipped cream +10 |

Seeding is skipped when `product_options` already contains any row.
