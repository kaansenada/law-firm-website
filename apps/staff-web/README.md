# staff-web: the staff inbox

The office logs in here to read the messages from the contact form. It calls only
`contracts/staff-bff.yaml`, on its own address: `/api` is passed on to the staff BFF on
`http://localhost:8081` (`apps/staff-bff`), so there is no CORS.

```bash
npm ci
npm run dev                        # http://localhost:4322
npm test
npm run build && npm run preview   # the same port, with the content security policy
npm run gen:api                    # after the contract changes
```

Start the staff BFF first; the root `README.md` explains the settings and the password hash.

It shares the colours and base styles of `apps/public-web/src/styles` and a few helpers from
`apps/public-web/src/lib`. Those files are imported from there, so they must not import packages.

The content security policy and the other security headers are sent by `npm run preview` only.
The dev server needs inline scripts and goes without them.
