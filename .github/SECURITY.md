# Security

## Supported versions

Only the latest release gets fixes.

## Report a problem

Please do not describe a vulnerability in a public issue. Use [Report a vulnerability](https://github.com/adentxxx/raydial/security/advisories/new) instead: only the owner sees it. / Не описывайте уязвимость в открытом issue. Отправьте её по ссылке выше: сообщение увидит только владелец.

## Is my copy genuine?

Download Raydial only from [Releases](https://github.com/adentxxx/raydial/releases). Every official build is signed with one key. To check a file, run `apksigner verify --print-certs raydial-*.apk` and compare the SHA-256 digest of the certificate:

```
743bf24b54d530dc76dec0ac8599a831b4af73056d220115c96e41eaae570057
```

Raydial asks for no permissions and has no internet access. If a copy asks for any, it is not ours.
