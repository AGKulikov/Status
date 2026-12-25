#!/usr/bin/env python3
"""Stage, sign, or verify reviewed Navigator startup updates from signed 3.5.8."""
import argparse
import copy
import hashlib
import json
import os
from pathlib import Path
import re
import tempfile
import zipfile

if __package__:
    from .navigation_startup_manifest import check_manifest, patch_manifest, verify_bridge, dex_class_definitions
    from .navigation_startup_payload import native_payload, BOUNDARY
    from .sign_natro_candidate import CERT, payload_hashes, run, sha256, signature_entry, check_version_step
    from .verify_kx11_navigation_pair import verify_signer, verify_zipalign
else:
    from navigation_startup_manifest import check_manifest, patch_manifest, verify_bridge, dex_class_definitions
    from navigation_startup_payload import native_payload, BOUNDARY
    from sign_natro_candidate import CERT, payload_hashes, run, sha256, signature_entry, check_version_step
    from verify_kx11_navigation_pair import verify_signer, verify_zipalign

BASE_SHA = "364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778"
OLD_CODE, NEW_CODE = 739564639, 739564640
OLD_NAME, NEW_NAME = "30.3.0 Natro 3.5.8", "30.3.0 Natro 3.6.3"
VERSIONS = dict(old_code=OLD_CODE, new_code=NEW_CODE, old_name=OLD_NAME, new_name=NEW_NAME)
MANIFEST = "AndroidManifest.xml"
UNSIGNED = "Navigator-30.3.0-Natro-3.6.3-unsigned.apk"
SIGNED = "Navigator-30.3.0-Natro-3.6.3-signed.apk"
METADATA = "navigator-candidate.json"
REPORT = "navigator-release-report.json"
PREVIOUS_363_SHA = "db86f0f147acdcfd8a5cf0fc5c25ed004132174d62224f71b39ded4157fe7d36"
PREVIOUS_364_SHA = "df5dc252b62259a95cac4af6583fee9f93c6546da000aa5e703ecb540ef3b1be"
PREVIOUS_365_SHA = "fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b"

PREVIOUS_366_SHA = "7bfc5aa9c988d41e0fa9502e3171b6d0d99858a2ee2c7d59c2d1cce3aadb3763"
PREVIOUS_367_SHA = "ce66fbcc0574bfc120dd750f01f327562b2b9458cc68f7cf630c1efd4670463a"

PREVIOUS_368_SHA = "0ead073b18c8b8933f4eda763e21000213ff88923ee1724a59d9f19b803dc131"

PREVIOUS_369_SHA = "6b3d4ccccce9b0719b2177f9f7b78492b7250308b78c039d2687757e5b3193d7"

PREVIOUS_370_SHA = "4a78c13a864b212c0c1befa1a9ed4077b90390bee674f5e0e17afd552a2135ae"
PREVIOUS_371_SHA = "52d9be3f428bf813d0dad36017c1b8e0c8480a16fe995cceb3fa29b5b9b01409"
PREVIOUS_372_SHA = "e57c3c00cd349bda4f6ed1d7fa0acab5b4dff5d81fa4f0270896ff7aab83a0eb"
PREVIOUS_373_SHA = "6a7870db31a7a56ecc17cc86acbd39bda52783a1ae00e7f3e35bd5faeff92834"

PREVIOUS_374_SHA = "55760690d848c6e3f89f0242b1b6d42792e6188e1f7d1de7c5ad1195e2c131f6"

PREVIOUS_375_SHA = "d5ca3b3301789b0c113f82b5dbb4c674c9aa734d3ef698770859db8e05a5d172"
PREVIOUS_376_SHA = "5a9bcb9cc0b69fd086504df5a9e1898370e29c8a29dde8ef81af2fd7246f543f"
PREVIOUS_377_SHA = "0bdfeb1400f7b56242dcd6c8f72698084e9cc864343eb69604aacb4306aa0282"
PREVIOUS_378_SHA = "91caa8cead82448b71a9ebc8f0f09880b98aa40ea38a8b63745b5c774a54e530"
PREVIOUS_379_SHA = "14d71d103b3fd3dafe980bd5fc0ebe97222528675d4a7c524aeb63198239f13a"
PREVIOUS_380_SHA = "91dd3294d58b3a90c9f87bd6a6a0f1b7032029495e22ccee27db8af669202da1"
PREVIOUS_381_SHA = "d2e915a01a85c9e5569f729bfd2fea9763ce459bd6d6f3058e1ecc11c6b46721"
PREVIOUS_382_SHA = "92de2bdebad51a0f2860b662e940f01962bc2bc25e9601ba08ac0b2e744a99e1"
PREVIOUS_383_SHA = "00d4ff03de10e433d3af7cd1072b3413488e96a47509e231bd650aa8bcd28797"
PREVIOUS_384_SHA = "bdfaa5a116312d4199b4f81f4d6bd4c2619df6f8a62bf1a9f68c4b9bb9524b04"
PREVIOUS_385_SHA = "8db5f20c54f56e48245281d06da5ecaa86226e779f97be9de0b6d586595c658c"
PREVIOUS_386_SHA = "93fcb55121e249a9160bbb38d49280b1898b1c321292053153c062aa638ad31c"
PREVIOUS_387_SHA = "822c281f66f26cb3d23052fbd1a73c06cde373b330d223c8c42929ef5c8b798e"
PREVIOUS_388_SHA = "2604df4d14e6fc296e7504ded4542e5ef534cbbbfe698e34848e5c7a8d114245"
PREVIOUS_390_SHA = "0a04b876f211ef411b6121edd52afa7e705171767625c6a5048afe87455101f5"
PREVIOUS_391_SHA = "fc8332dc751d7042d1581d7d4e07ddfc57af64e342c6e06a6d0616469e3c8c74"
PREVIOUS_392_SHA = "320167d58b574dac073775d5a6ac658d6064229cdcbc49295ad6f173d18c2f9b"
PREVIOUS_393_SHA = "927f0887bf228af67412aa446812299792a5bf41fcfaf6415b7dc5300eedc91e"
PREVIOUS_394_SHA = "c260fa8d823b607743436496e94ef5ce48743e507191e914723f7b8c2ec2a802"
PREVIOUS_395_SHA = "82f36d1ff51b6e76364133664dd207305cadfcb76596416e682b9c3c8203b7f5"
PREVIOUS_397_SHA = "f4a2af62c98458c24133c7f59f51848bf09f796b1b06538400809f05ad566062"
PREVIOUS_398_SHA = "c7734a557b6639ef092587a767a4628ca2c7b62226531168dfaec1bfdc9c9dfe"
PREVIOUS_401_SHA = "e7b9ff6600192b7fcbc8e1d4f2237de1d8afc59d86adc3e7108013c84bdf2f50"
PREVIOUS_409_SHA = "ea99312f653550dc96001ad4ef249d10d1834d77f3a8e5dd1ccb8697c1072dac"
PREVIOUS_412_SHA = "a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38"
PREVIOUS_411_SHA = "7b4df32fe533c63a7fb4e814be2616c73246561c8a4cb1ad82a5a80239476b57"
PREVIOUS_410_SHA = "7dace1ed0aa2943c6d62a336966c94a8b41daa2d1f8e2ddf09803383e6e91102"
PREVIOUS_408_SHA = "e74bd644f666c5ed34116f28080cfcb572760cefff50a5dd28d6ac34ce4bb4eb"
PREVIOUS_407_SHA = "83ece9dcfa8445b3abce2aa5750dcb01cb4e5638455201bc921325508e1804cf"
PREVIOUS_406_SHA = "46968b057f8e37ce167fb8c0e21d2ecaa3b82b25061854cfa9a3261d3d3a3989"
PREVIOUS_405_SHA = "e4cb845bc61d3572623d1ed69397f9a66915ee759545ed650c0daa3bfa8936af"
PREVIOUS_403_SHA = "4528b6fdb1bb270c46ecfdc096a6dc5c9da71b8a959025b6c2b38f78779dddc9"
PREVIOUS_402_SHA = "49aa73bd95b263b026b44a0adfc02e710781cf5be830fdb7c4976d2b0141d765"
PREVIOUS_400_SHA = "f67e59fd1394edd3dc09974e2607c749d702581fa1d51412127cb9615a1314cb"
PREVIOUS_399_SHA = "8016e3d335c065e02971cfca9c4885ac5d0382f68e5c698e1815bc65430c10c9"
PREVIOUS_389_SHA = "e135afe5c6ff97c3cbe8a02f507962f572eb5ebad9ae098ffc18f1c7777a52d5"

def release_options(version="3.6.3"):
    """Keep the historical 3.6.3 default; future releases require explicit review."""
    if version == "3.6.3":
        return dict(version=version, versions=dict(VERSIONS), unsigned=UNSIGNED, signed=SIGNED,
                    previous_name=OLD_NAME, previous_code=OLD_CODE, previous_sha=BASE_SHA)
    if version == "3.6.4":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564641, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.4"),
                    unsigned="Navigator-30.3.0-Natro-3.6.4-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.4-signed.apk",
                    previous_name=NEW_NAME, previous_code=NEW_CODE, previous_sha=PREVIOUS_363_SHA)
    if version == "3.6.5":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564642, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.5"),
                    unsigned="Navigator-30.3.0-Natro-3.6.5-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.5-signed.apk",
                    previous_name="30.3.0 Natro 3.6.4", previous_code=739564641,
                    previous_sha=PREVIOUS_364_SHA)
    if version == "3.6.6":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564643, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.6"),
                    unsigned="Navigator-30.3.0-Natro-3.6.6-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.6-signed.apk",
                    previous_name="30.3.0 Natro 3.6.5", previous_code=739564642,
                    previous_sha=PREVIOUS_365_SHA)
    if version == "3.6.7":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564644, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.7"),
                    unsigned="Navigator-30.3.0-Natro-3.6.7-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.7-signed.apk",
                    previous_name="30.3.0 Natro 3.6.6", previous_code=739564643,
                    previous_sha=PREVIOUS_366_SHA)
    if version == "3.6.8":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564645, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.8"),
                    unsigned="Navigator-30.3.0-Natro-3.6.8-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.8-signed.apk",
                    previous_name="30.3.0 Natro 3.6.7", previous_code=739564644,
                    previous_sha=PREVIOUS_367_SHA)
    if version == "3.6.9":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564646, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.6.9"),
                    unsigned="Navigator-30.3.0-Natro-3.6.9-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.6.9-signed.apk",
                    previous_name="30.3.0 Natro 3.6.8", previous_code=739564645,
                    previous_sha=PREVIOUS_368_SHA)
    if version == "3.7.0":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564647, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.0"),
                    unsigned="Navigator-30.3.0-Natro-3.7.0-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.0-signed.apk",
                    previous_name="30.3.0 Natro 3.6.9", previous_code=739564646,
                    previous_sha=PREVIOUS_369_SHA)
    if version == "3.7.1":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564648, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.1"),
                    unsigned="Navigator-30.3.0-Natro-3.7.1-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.1-signed.apk",
                    previous_name="30.3.0 Natro 3.7.0", previous_code=739564647,
                    previous_sha=PREVIOUS_370_SHA)
    if version == "3.7.2":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564649, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.2"),
                    unsigned="Navigator-30.3.0-Natro-3.7.2-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.2-signed.apk",
                    previous_name="30.3.0 Natro 3.7.1", previous_code=739564648,
                    previous_sha=PREVIOUS_371_SHA)
    if version == "3.7.3":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564650, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.3"),
                    unsigned="Navigator-30.3.0-Natro-3.7.3-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.3-signed.apk",
                    previous_name="30.3.0 Natro 3.7.2", previous_code=739564649,
                    previous_sha=PREVIOUS_372_SHA)
    if version == "3.7.4":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564651, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.4"),
                    unsigned="Navigator-30.3.0-Natro-3.7.4-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.4-signed.apk",
                    previous_name="30.3.0 Natro 3.7.3", previous_code=739564650,
                    previous_sha=PREVIOUS_373_SHA)
    if version == "3.7.5":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564652, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.5"),
                    unsigned="Navigator-30.3.0-Natro-3.7.5-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.5-signed.apk",
                    previous_name="30.3.0 Natro 3.7.4", previous_code=739564651,
                    previous_sha=PREVIOUS_374_SHA)
    if version == "3.7.6":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564653, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.6"),
                    unsigned="Navigator-30.3.0-Natro-3.7.6-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.6-signed.apk",
                    previous_name="30.3.0 Natro 3.7.5", previous_code=739564652,
                    previous_sha=PREVIOUS_375_SHA)
    if version == "3.7.7":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564654, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.7"),
                    unsigned="Navigator-30.3.0-Natro-3.7.7-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.7-signed.apk",
                    previous_name="30.3.0 Natro 3.7.6", previous_code=739564653,
                    previous_sha=PREVIOUS_376_SHA)
    if version == "3.7.8":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564655, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.8"),
                    unsigned="Navigator-30.3.0-Natro-3.7.8-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.8-signed.apk",
                    previous_name="30.3.0 Natro 3.7.7", previous_code=739564654,
                    previous_sha=PREVIOUS_377_SHA)
    if version == "3.7.9":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564656, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.7.9"),
                    unsigned="Navigator-30.3.0-Natro-3.7.9-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.7.9-signed.apk",
                    previous_name="30.3.0 Natro 3.7.8", previous_code=739564655,
                    previous_sha=PREVIOUS_378_SHA)
    if version == "3.8.0":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564657, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.0"),
                    unsigned="Navigator-30.3.0-Natro-3.8.0-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.0-signed.apk",
                    previous_name="30.3.0 Natro 3.7.9", previous_code=739564656,
                    previous_sha=PREVIOUS_379_SHA)
    if version == "3.8.1":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564658, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.1"),
                    unsigned="Navigator-30.3.0-Natro-3.8.1-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.1-signed.apk",
                    previous_name="30.3.0 Natro 3.8.0", previous_code=739564657,
                    previous_sha=PREVIOUS_380_SHA)
    if version == "3.8.2":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564659, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.2"),
                    unsigned="Navigator-30.3.0-Natro-3.8.2-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.2-signed.apk",
                    previous_name="30.3.0 Natro 3.8.1", previous_code=739564658,
                    previous_sha=PREVIOUS_381_SHA)
    if version == "3.8.3":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564660, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.3"),
                    unsigned="Navigator-30.3.0-Natro-3.8.3-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.3-signed.apk",
                    previous_name="30.3.0 Natro 3.8.2", previous_code=739564659,
                    previous_sha=PREVIOUS_382_SHA)
    if version == "3.8.4":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564661, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.4"),
                    unsigned="Navigator-30.3.0-Natro-3.8.4-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.4-signed.apk",
                    previous_name="30.3.0 Natro 3.8.3", previous_code=739564660,
                    previous_sha=PREVIOUS_383_SHA)
    if version == "3.8.5":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564662, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.5"),
                    unsigned="Navigator-30.3.0-Natro-3.8.5-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.5-signed.apk",
                    previous_name="30.3.0 Natro 3.8.4", previous_code=739564661,
                    previous_sha=PREVIOUS_384_SHA)
    if version == "3.8.6":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564663, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.6"),
                    unsigned="Navigator-30.3.0-Natro-3.8.6-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.6-signed.apk",
                    previous_name="30.3.0 Natro 3.8.5", previous_code=739564662,
                    previous_sha=PREVIOUS_385_SHA)
    if version == "3.8.7":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564664, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.7"),
                    unsigned="Navigator-30.3.0-Natro-3.8.7-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.7-signed.apk",
                    previous_name="30.3.0 Natro 3.8.6", previous_code=739564663,
                    previous_sha=PREVIOUS_386_SHA)
    if version == "3.8.8":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564665, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.8"),
                    unsigned="Navigator-30.3.0-Natro-3.8.8-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.8-signed.apk",
                    previous_name="30.3.0 Natro 3.8.7", previous_code=739564664,
                    previous_sha=PREVIOUS_387_SHA)
    if version == "3.8.9":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564666, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.8.9"),
                    unsigned="Navigator-30.3.0-Natro-3.8.9-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.8.9-signed.apk",
                    previous_name="30.3.0 Natro 3.8.8", previous_code=739564665,
                    previous_sha=PREVIOUS_388_SHA)
    if version == "3.9.0":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564667, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.0"),
                    unsigned="Navigator-30.3.0-Natro-3.9.0-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.0-signed.apk",
                    previous_name="30.3.0 Natro 3.8.9", previous_code=739564666,
                    previous_sha=PREVIOUS_389_SHA)
    if version == "3.9.1":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564668, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.1"),
                    unsigned="Navigator-30.3.0-Natro-3.9.1-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.1-signed.apk",
                    previous_name="30.3.0 Natro 3.9.0", previous_code=739564667,
                    previous_sha=PREVIOUS_390_SHA)
    if version == "3.9.2":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564669, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.2"),
                    unsigned="Navigator-30.3.0-Natro-3.9.2-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.2-signed.apk",
                    previous_name="30.3.0 Natro 3.9.1", previous_code=739564668,
                    previous_sha=PREVIOUS_391_SHA)
    if version == "3.9.3":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564670, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.3"),
                    unsigned="Navigator-30.3.0-Natro-3.9.3-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.3-signed.apk",
                    previous_name="30.3.0 Natro 3.9.2", previous_code=739564669,
                    previous_sha=PREVIOUS_392_SHA)
    if version == "3.9.4":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564671, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.4"),
                    unsigned="Navigator-30.3.0-Natro-3.9.4-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.4-signed.apk",
                    previous_name="30.3.0 Natro 3.9.3", previous_code=739564670,
                    previous_sha=PREVIOUS_393_SHA)
    if version == "4.1.3":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564690, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.1.3"),
                    unsigned="Navigator-30.3.0-Natro-4.1.3-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.1.3-signed.apk",
                    previous_name="30.3.0 Natro 4.1.2", previous_code=739564689,
                    previous_sha=PREVIOUS_412_SHA)
    if version == "4.1.2":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564689, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.1.2"),
                    unsigned="Navigator-30.3.0-Natro-4.1.2-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.1.2-signed.apk",
                    previous_name="30.3.0 Natro 4.1.1", previous_code=739564688,
                    previous_sha=PREVIOUS_411_SHA)
    if version == "4.1.1":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564688, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.1.1"),
                    unsigned="Navigator-30.3.0-Natro-4.1.1-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.1.1-signed.apk",
                    previous_name="30.3.0 Natro 4.1.0", previous_code=739564687,
                    previous_sha=PREVIOUS_410_SHA)
    if version == "4.1.0":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564687, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.1.0"),
                    unsigned="Navigator-30.3.0-Natro-4.1.0-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.1.0-signed.apk",
                    previous_name="30.3.0 Natro 4.0.9", previous_code=739564686,
                    previous_sha=PREVIOUS_409_SHA)
    if version == "4.0.9":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564686, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.9"),
                    unsigned="Navigator-30.3.0-Natro-4.0.9-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.9-signed.apk",
                    previous_name="30.3.0 Natro 4.0.8", previous_code=739564685,
                    previous_sha=PREVIOUS_408_SHA)
    if version == "4.0.8":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564685, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.8"),
                    unsigned="Navigator-30.3.0-Natro-4.0.8-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.8-signed.apk",
                    previous_name="30.3.0 Natro 4.0.7", previous_code=739564684,
                    previous_sha=PREVIOUS_407_SHA)
    if version == "4.0.7":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564684, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.7"),
                    unsigned="Navigator-30.3.0-Natro-4.0.7-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.7-signed.apk",
                    previous_name="30.3.0 Natro 4.0.6", previous_code=739564683,
                    previous_sha=PREVIOUS_406_SHA)
    if version == "4.0.6":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564683, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.6"),
                    unsigned="Navigator-30.3.0-Natro-4.0.6-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.6-signed.apk",
                    previous_name="30.3.0 Natro 4.0.5", previous_code=739564682,
                    previous_sha=PREVIOUS_405_SHA)
    if version == "4.0.5":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564682, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.5"),
                    unsigned="Navigator-30.3.0-Natro-4.0.5-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.5-signed.apk",
                    previous_name="30.3.0 Natro 4.0.3", previous_code=739564680,
                    previous_sha=PREVIOUS_403_SHA)
    if version == "4.0.4":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564681, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.4"),
                    unsigned="Navigator-30.3.0-Natro-4.0.4-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.4-signed.apk",
                    previous_name="30.3.0 Natro 4.0.3", previous_code=739564680,
                    previous_sha=PREVIOUS_403_SHA)
    if version == "4.0.3":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564680, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.3"),
                    unsigned="Navigator-30.3.0-Natro-4.0.3-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.3-signed.apk",
                    previous_name="30.3.0 Natro 4.0.2", previous_code=739564679,
                    previous_sha=PREVIOUS_402_SHA)
    if version == "4.0.2":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564679, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.2"),
                    unsigned="Navigator-30.3.0-Natro-4.0.2-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.2-signed.apk",
                    previous_name="30.3.0 Natro 4.0.1", previous_code=739564678,
                    previous_sha=PREVIOUS_401_SHA)
    if version == "4.0.1":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564678, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.1"),
                    unsigned="Navigator-30.3.0-Natro-4.0.1-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.1-signed.apk",
                    previous_name="30.3.0 Natro 4.0.0", previous_code=739564677,
                    previous_sha=PREVIOUS_400_SHA)
    if version == "4.0.0":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564677, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 4.0.0"),
                    unsigned="Navigator-30.3.0-Natro-4.0.0-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-4.0.0-signed.apk",
                    previous_name="30.3.0 Natro 3.9.9", previous_code=739564676,
                    previous_sha=PREVIOUS_399_SHA)
    if version == "3.9.9":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564676, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.9"),
                    unsigned="Navigator-30.3.0-Natro-3.9.9-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.9-signed.apk",
                    previous_name="30.3.0 Natro 3.9.8", previous_code=739564675,
                    previous_sha=PREVIOUS_398_SHA)
    if version == "3.9.8":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564675, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.8"),
                    unsigned="Navigator-30.3.0-Natro-3.9.8-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.8-signed.apk",
                    previous_name="30.3.0 Natro 3.9.7", previous_code=739564674,
                    previous_sha=PREVIOUS_397_SHA)
    if version == "3.9.7":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564674, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.7"),
                    unsigned="Navigator-30.3.0-Natro-3.9.7-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.7-signed.apk",
                    previous_name="30.3.0 Natro 3.9.5", previous_code=739564672,
                    previous_sha=PREVIOUS_395_SHA)
    if version == "3.9.6":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564673, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.6"),
                    unsigned="Navigator-30.3.0-Natro-3.9.6-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.6-signed.apk",
                    previous_name="30.3.0 Natro 3.9.5", previous_code=739564672,
                    previous_sha=PREVIOUS_395_SHA)
    if version == "3.9.5":
        return dict(version=version,
                    versions=dict(old_code=OLD_CODE, new_code=739564672, old_name=OLD_NAME,
                                  new_name="30.3.0 Natro 3.9.5"),
                    unsigned="Navigator-30.3.0-Natro-3.9.5-unsigned.apk",
                    signed="Navigator-30.3.0-Natro-3.9.5-signed.apk",
                    previous_name="30.3.0 Natro 3.9.4", previous_code=739564671,
                    previous_sha=PREVIOUS_394_SHA)
    raise ValueError("Navigator release has not been reviewed: " + str(version))


def previous_signature(args, options, baseline, sdk):
    """The payload baseline and the APK being updated are separate pinned inputs."""
    # 4.0.0 was signed privately. Only staging runs on the public runner.
    # Check the 3.9.9 -> 4.0.0 reference there, and require the actual signed
    # 4.0.0 APK plus a single increment at offline signing and verification.
    if options["version"] == "4.0.1" and args.action == "stage":
        check_version_step("ru.yandex.yandexnavi", options["version"], options["previous_code"],
                           options["versions"]["new_code"], options["previous_sha"])
        options = release_options("4.0.0")
    previous = getattr(args, "previous_apk", None)
    if options["version"] == "3.6.3":
        if previous is not None and sha256(previous) != BASE_SHA:
            raise ValueError("Historical 3.6.3 update must retain its pinned previous APK")
        previous = baseline
    elif previous is None:
        raise ValueError(f"Navigator {options['version']} requires the {options['previous_name']} reference APK")
    if sha256(previous) != options["previous_sha"]:
        raise ValueError("Previous Navigator does not match its pinned signed release")
    signature = verify_signer(sdk / "apksigner", previous, ("v2", "v3"))
    if options["version"] != "3.6.3":
        badging = run(sdk / "aapt", "dump", "badging", previous).stdout
        identity = ("package: name='ru.yandex.yandexnavi' "
                    f"versionCode='{options['previous_code']}' "
                    f"versionName='{options['previous_name']}'")
        if not badging.startswith(identity):
            raise ValueError("Previous Navigator identity differs from the reviewed release")
        check_version_step("ru.yandex.yandexnavi", options["version"], options["previous_code"],
                           options["versions"]["new_code"], options["previous_sha"])
        run(sdk / "apksigner", "verify", "--min-sdk-version", "28", "--max-sdk-version", "28", previous)
        verify_zipalign(sdk / "zipalign", previous)
    return signature


def check_payload(apk, expected):
    if payload_hashes(apk) != expected:
        raise ValueError("Navigator differs from the tested bridge or pinned baseline")


def save_json(path, data):
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def publish(files, directory):
    # Each file is complete before it becomes visible. An identical rerun can complete a
    # partial publication; an existing artifact from a different candidate cannot be replaced.
    for src in files:
        dst = directory / src.name
        try:
            os.link(src, dst)
        except FileExistsError:
            if sha256(src) != sha256(dst):
                raise ValueError("Existing output differs: " + dst.name)


def provenance(args):
    if (not all(re.fullmatch(r"[0-9a-f]{40}", value) for value in (args.source_commit, args.source_tree))
            or not re.fullmatch(r"[1-9][0-9]*", args.run)):
        raise ValueError("Invalid packaging source or CI run")
    options = release_options(getattr(args, "version", "3.6.3"))
    record = dict(sourceCommit=args.source_commit, sourceTree=args.source_tree, ciRunId=args.run,
                  package="ru.yandex.yandexnavi",
                  versionName=options["versions"]["new_name"], versionCode=options["versions"]["new_code"],
                  previousVersionName=options["previous_name"], previousVersionCode=options["previous_code"],
                  previousSha256=options["previous_sha"], pairVersion=options["version"],
                  startupDiagnosticsRequireNavigatorVersion=options["versions"]["new_name"])
    if options["version"] == "4.0.1":
        record["stagingReference"] = dict(versionName="30.3.0 Natro 3.9.9", versionCode=739564676,
                                         sha256=PREVIOUS_399_SHA)
    if options["version"] != "3.6.3":
        record["packagingBaseline"] = dict(versionName=OLD_NAME, versionCode=OLD_CODE, sha256=BASE_SHA)
    return record


def verify_build_identity(bridge, version):
    # The compile-time identity is folded into the bounded wire prefix by javac.
    # Older released formats remain verifiable by their original exact-source rules.
    if version in ("3.6.9", "3.7.0", "3.7.1", "3.7.2", "3.7.3", "3.7.4", "3.7.5", "3.7.6", "3.7.7", "3.7.8", "3.7.9", "3.8.0", "3.8.1", "3.8.2", "3.8.3", "3.8.4", "3.8.5", "3.8.6", "3.8.7", "3.8.8", "3.8.9", "3.9.0", "3.9.1", "3.9.2", "3.9.3", "3.9.4", "3.9.5", "3.9.6", "3.9.7", "3.9.8", "3.9.9", "4.0.0", "4.0.1", "4.0.2", "4.0.3", "4.0.4", "4.0.5", "4.0.6", "4.0.7", "4.0.8", "4.0.9", "4.1.0", "4.1.1", "4.1.2", "4.1.3"):
        wire_format = "2" if version == "3.6.9" else "3"
        expected = ("v=1;mod=" + version + ";format=" + wire_format + ";role=").encode("ascii")
        if expected not in bridge:
            raise ValueError("Navigator compiled startup identity differs from packaging version")


def process(args):
    record = provenance(args)
    options = release_options(getattr(args, "version", "3.6.3"))
    versions = options["versions"]
    unsigned_name, signed_name = options["unsigned"], options["signed"]
    sdk, baseline = args.sdk, args.baseline
    if sha256(baseline) != BASE_SHA:
        raise ValueError("Exact signed Navigator 3.5.8 baseline required")
    signer, align, aapt = (sdk / name for name in ("apksigner", "zipalign", "aapt"))
    baseline_signature = verify_signer(signer, baseline, ("v2", "v3"))
    previous_verification = (baseline_signature if options["version"] == "3.6.3"
                             and getattr(args, "previous_apk", None) is None
                             else previous_signature(args, options, baseline, sdk))
    expected = payload_hashes(baseline)
    with zipfile.ZipFile(baseline) as archive:
        replacement = patch_manifest(archive.read(MANIFEST), **versions)
    bridge = (args.candidate / "classes19.dex").read_bytes()
    bridge_evidence = verify_bridge(bridge)
    verify_build_identity(bridge, options["version"])
    replacements = {MANIFEST: replacement, "classes19.dex": bridge}
    native_boundary = None
    if options["version"] in ("3.6.7", "3.6.8", "3.6.9", "3.7.0", "3.7.1", "3.7.2", "3.7.3", "3.7.4", "3.7.5", "3.7.6", "3.7.7", "3.7.8", "3.7.9", "3.8.0", "3.8.1", "3.8.2", "3.8.3", "3.8.4", "3.8.5", "3.8.6", "3.8.7", "3.8.8", "3.8.9", "3.9.0", "3.9.1", "3.9.2", "3.9.3", "3.9.4", "3.9.5", "3.9.6", "3.9.7", "3.9.8", "3.9.9", "4.0.0", "4.0.1", "4.0.2", "4.0.3", "4.0.4", "4.0.5", "4.0.6", "4.0.7", "4.0.8", "4.0.9", "4.1.0", "4.1.1", "4.1.2", "4.1.3"):
        definitions = dex_class_definitions(bridge)
        for required in ("Lru/natro/navigation/NavigatorStartupHooks;", "Lru/natro/navigation/NavigatorStartupSpans;"):
            if required not in definitions:
                raise ValueError("Navigator phase ABI missing: " + required)
        native, native_boundary = native_payload(baseline)
        replacements.update(native)
        for name, data in native.items():
            expected[name] = hashlib.sha256(data).hexdigest()
            if args.action != "stage" and (args.candidate / name).read_bytes() != data:
                raise ValueError("Native startup DEX differs from pinned reproducible patch: " + name)
        if args.action != "stage" and json.loads((args.candidate / BOUNDARY).read_text()) != native_boundary:
            raise ValueError("Native startup boundary evidence differs")
    expected[MANIFEST] = hashlib.sha256(replacement).hexdigest()
    expected["classes19.dex"] = hashlib.sha256(bridge).hexdigest()
    record.update(changedPayload=list(replacements),
                  changedEntryHashes={name: expected[name] for name in replacements},
                  unchangedPayloadEntries=len(expected) - len(replacements), ciBridgeSha256=expected["classes19.dex"],
                  manifestSemanticsOnlyVersionAndFactoryChanged=True,
                  manifestSemanticChanges=["manifest.android:versionCode", "manifest.android:versionName",
                                           "application.android:appComponentFactory"],
                  providersComponentsPermissionsUnchanged=True, **bridge_evidence)
    if native_boundary is not None:
        record["nativeStartupBoundary"] = native_boundary
    candidate = args.candidate
    unsigned = candidate / unsigned_name
    if args.action == "stage":
        root = Path(__file__).resolve().parents[1]
        actual = run("git", "-C", root, "rev-parse", "HEAD", "HEAD^{tree}").stdout.splitlines()
        if actual != [args.source_commit, args.source_tree]:
            raise ValueError("Packaging checkout differs from the supplied commit/tree")
        candidate.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=candidate) as directory:
            work = Path(directory)
            raw = work / "unaligned.apk"
            with zipfile.ZipFile(baseline) as src, zipfile.ZipFile(raw, "w") as dst:
                dst.comment = src.comment
                for entry in src.infolist():
                    if not signature_entry(entry.filename):
                        dst.writestr(copy.copy(entry), replacements.get(entry.filename, src.read(entry)))
            staged = work / unsigned_name
            run(align, "-f", "-P", "16", "4", raw, staged)
            verify_zipalign(align, staged)
            check_manifest(aapt, baseline, staged, **versions)
            check_payload(staged, expected)
            record.update(unsignedFile=unsigned_name, unsignedSha256=sha256(staged))
            save_json(work / METADATA, record)
            files = [staged, work / METADATA]
            if native_boundary is not None:
                save_json(work / BOUNDARY, native_boundary)
                files.append(work / BOUNDARY)
                for name, data in native.items():
                    (work / name).write_bytes(data)
                    files.append(work / name)
            publish(files, candidate)
        return record

    record.update(unsignedFile=unsigned_name, unsignedSha256=sha256(unsigned))
    if json.loads((candidate / METADATA).read_text()) != record:
        raise ValueError("Navigator candidate metadata or unsigned APK differs from CI")
    check_payload(unsigned, expected)
    verify_zipalign(align, unsigned)
    check_manifest(aapt, baseline, unsigned, **versions)
    if args.action == "sign":
        args.output.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=args.output) as directory:
            work = Path(directory)
            signed = work / signed_name
            run(signer, "sign", "--ks", args.keystore, "--ks-key-alias", "status-widget-ha",
                "--ks-pass", "file:" + str(args.password_file), "--v1-signing-enabled", "true",
                "--v2-signing-enabled", "true", "--v3-signing-enabled", "true",
                "--v4-signing-enabled", "false", "--out", signed, unsigned)
            result, signature = signed_report(signed, signer, align, expected, record)
            evidence = work / "navigator-signature-verification.txt"
            evidence.write_text(signature + ("\nPrevious Navigator:\n" if options["version"] == "3.6.3"
                                             else "\nPrevious installed Navigator:\n") + previous_verification
                                + ("\nPackaging baseline Navigator:\n" + baseline_signature
                                   if options["version"] != "3.6.3" else ""), encoding="utf-8")
            save_json(work / REPORT, result)
            publish([signed, evidence, work / REPORT], args.output)
        return result
    result, _ = signed_report(args.output / signed_name, signer, align, expected, record)
    if json.loads((args.output / REPORT).read_text()) != result:
        raise ValueError("Signed Navigator differs from release report")
    return result


def signed_report(signed, signer, align, expected, record):
    verification = verify_signer(signer, signed, ("v2", "v3"))
    run(signer, "verify", "--min-sdk-version", "28", "--max-sdk-version", "28", signed)
    verify_zipalign(align, signed)
    check_payload(signed, expected)
    options = release_options(record["pairVersion"])
    if options["version"] != "3.6.3":
        record = dict(record, installOverMetadataVerified=True)
    return dict(record, apk=options["signed"], sha256=sha256(signed), size=signed.stat().st_size,
                certificateSha256=CERT, signatureV2=True, signatureV3=True, exactApi28=True,
                zipalign16KiB=True, physicalKx11Verification="pending"), verification


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="action", required=True)
    for action in ("stage", "sign", "verify"):
        command = commands.add_parser(action)
        command.add_argument("--version", choices=("3.6.3", "3.6.4", "3.6.5", "3.6.6", "3.6.7", "3.6.8", "3.6.9", "3.7.0", "3.7.1", "3.7.2", "3.7.3", "3.7.4", "3.7.5", "3.7.6", "3.7.7", "3.7.8", "3.7.9", "3.8.0", "3.8.1", "3.8.2", "3.8.3", "3.8.4", "3.8.5", "3.8.6", "3.8.7", "3.8.8", "3.8.9", "3.9.0", "3.9.1", "3.9.2", "3.9.3", "3.9.4", "3.9.5", "3.9.6", "3.9.7", "3.9.8", "3.9.9", "4.0.0", "4.0.1", "4.0.2", "4.0.3", "4.0.4", "4.0.5", "4.0.6", "4.0.7", "4.0.8", "4.0.9", "4.1.0", "4.1.1", "4.1.2", "4.1.3"), default="3.6.3")
        command.add_argument("--previous-apk", type=Path,
                             help="Pinned previous signed APK (4.0.1: 3.9.9 for stage, 4.0.0 for sign/verify)")
        paths = ["baseline", "sdk", "candidate"]
        if action != "stage":
            paths.append("output")
        if action == "sign":
            paths.extend(["keystore", "password-file"])
        for name in paths:
            command.add_argument("--" + name, type=Path, required=True)
        for name in ("source-commit", "source-tree", "run"):
            command.add_argument("--" + name, required=True)
    print(json.dumps(process(parser.parse_args()), indent=2))


if __name__ == "__main__":
    main()
