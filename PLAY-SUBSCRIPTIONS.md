# HolySteps Google Play subscription catalog

The Play build expects these subscription products, each with active `monthly` and `yearly` base plans. Prices shown
are the US catalog prices; Play can convert them for other countries.

| Product ID | Monthly | Yearly | Access |
|---|---:|---:|---|
| `plan_faith` | $3.00 | $20.99 | Faith |
| `plan_fitness` | $3.00 | $22.99 | Fitness |
| `plan_cycle` | $3.00 | $20.99 | Women's Wellness |
| `plan_wellness` | $3.00 | $20.99 | Men's Wellness |
| `plan_choose_two` | $6.00 | $39.99 | The two plans selected in HolySteps |
| `plan_complete` | $10.00 | $66.99 | All four plans |

These are the owner's prices (Dec 17, 2026; Cycle yearly $20.99 since Dec 18, 2026). They match `Plans.kt`, `WebStore.kt`
and the server's `OWNER_PRICES`. The price a buyer is charged is the one set on each base plan in Play Console.

The "Access" names are also the display names to use in Play Console (HolySteps is a faith, fitness and wellness app:
never "Women's Health" / "Men's Health"). Product IDs stay as they are.

Put every base plan in the same Play subscription replacement path. HolySteps sends the currently owned purchase
token when the user changes products, and the server removes the replaced token's contribution exactly once before it
grants the new subscription. Couple, Family, Church, and Complete for two years are website products and are not Play
Billing products.

Before releasing, verify the product IDs and base-plan IDs with the tests in `PlayPlansTest.kt` and
`HolySteps-admin/test/playPlans.test.ts`.
