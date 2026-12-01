# Firestore rules tests

These run `../firestore.rules` on the Firestore emulator against the writes the app really makes (joining a group by
code, posting, Walk Safety, license redemption and the rest). Run them before deploying a rules change.

Needs Node 20+ and Java 11+.

```
cd rules-test
npm install
npm test
```
