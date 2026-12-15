# HolySteps Google Play subscription catalog

The Play build expects these subscription products, each with active `monthly` and `yearly` base plans. Prices shown
are the US catalog prices; Play can convert them for other countries.

| Product ID | Monthly | Yearly | Access |
|---|---:|---:|---|
| `plan_faith` | $6.99 | $49.99 | Faith |
| `plan_fitness` | $8.99 | $59.99 | Fitness |
| `plan_cycle` | $10.99 | $44.99 | Women's Wellness |
| `plan_wellness` | $10.99 | $49.99 | Men's Wellness |
| `plan_choose_two` | $12.99 | $79.99 | The two plans selected in HolySteps |
| `plan_complete` | $14.99 | $99.99 | All four plans |

The "Access" names are also the display names to use in Play Console (HolySteps is a faith, fitness and wellness app:
never "Women's Health" / "Men's Health"). Product IDs stay as they are.

Put every base plan in the same Play subscription replacement path. HolySteps sends the currently owned purchase
token when the user changes products, and the server removes the replaced token's contribution exactly once before it
grants the new subscription. Couple, Family, Church, and Complete for two years are website products and are not Play
Billing products.

Before releasing, verify the product IDs and base-plan IDs with the tests in `PlayPlansTest.kt` and
`HolySteps-admin/test/playPlans.test.ts`.
