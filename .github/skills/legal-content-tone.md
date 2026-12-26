# Skill: Legal content tone (Turkish bar advertising rules)

> Engineering guidance, not legal advice. The firm approves all public wording.

Turkish lawyers may not advertise (Avukatlık Kanunu art. 55 and the TBB rules on the
advertising ban). A lawyer's website may **inform**; it may not **promote**.

## Allowed
- Names, titles, bar association and registration number of the lawyers.
- Practice areas described factually.
- Address, phone, email, map, opening hours.
- Informative articles about the law.

## Avoid
| Avoid | Why | Instead |
|---|---|---|
| "en iyi", "lider", "uzman ekip" | Superlatives and self-praise | Describe the practice area factually |
| "garantili", "%100 başarı", "kesin sonuç" | Promises of outcomes | Leave it out |
| "kazandığımız davalar", client names or logos | Client references | Leave it out |
| Prices, discounts, "ücretsiz danışmanlık" | Soliciting clients | Leave it out |
| Pop-ups, "hemen arayın!" banners | Aggressive solicitation | A calm "İletişim" link |

## Reviews section: off by default
Showing client reviews may count as advertising. Build the section behind a feature flag
and keep it **off** by default. A local demo may turn it on with made-up sample reviews.
A published site would first need the firm's written confirmation; publishing is out of scope (`CLAUDE.md`).

## Voice
Formal "siz", short sentences, plain Turkish. Explain any legal term the first time it appears.
