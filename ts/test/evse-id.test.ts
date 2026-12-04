/*
 * Copyright (c) 2026 Julien Herr, and respective contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import { describe, expect, it } from "vite-plus/test";

import { EvseId, EvseIdDin, EvseIdIso } from "../src/index.js";

describe("EvseId", () => {
  it("parses ISO input", () => {
    expect(EvseId.parse("DE*AB7*E840*6487")?.toString()).toBe("DE*AB7*E840*6487");
    expect(EvseId.parse("DEAB7E8406487")?.toString()).toBe("DE*AB7*E8406487");
    expect(EvseId.parse("DE*DES*E*BMW*0113*2")?.toString()).toBe("DE*DES*E*BMW*0113*2");
  });

  it("parses ISO input in any case, the `E` id type included, and renders it in uppercase", () => {
    expect(EvseId.parse("fr*55c*e84400*svg*1")?.toString()).toBe("FR*55C*E84400*SVG*1");
    expect(EvseIdIso.parse("fr*55c*e84400*svg*1")?.toString()).toBe("FR*55C*E84400*SVG*1");
    expect(EvseId.parse("Fr*55C*e84400*SvG*1")).toStrictEqual(EvseId.parse("FR*55C*E84400*SVG*1"));
    expect(EvseId.parse("fr55ce844001")?.toString()).toBe("FR*55C*E844001");
  });

  it("parses DIN input", () => {
    expect(EvseId.parse("+49*810*000*438")?.toString()).toBe("+49*810*000*438");
    expect(EvseId.parse("49*810*000*438")?.toString()).toBe("+49*810*000*438");
  });

  it("rejects invalid values", () => {
    expect(EvseId.parse("+49*AB7*840*6487")).toBeNull();
    expect(EvseId.parse("NL*TNM*840*6487")).toBeNull();
    expect(EvseId.parse("ZZ*TNM*E840*64878")).toBeNull();
  });

  it("enforces EVSE size boundaries", () => {
    expect(EvseId.parse("DEAB7E1")).not.toBeNull();
    expect(EvseId.parse("DE*AB7*E1234567890ABCDEFGHIJ1234567890")).not.toBeNull();
    expect(EvseId.parse("DE*AB7*E1234567890ABCDEFGHIJ1234567890AB")).toBeNull();

    expect(EvseId.parse("+49*810*1")).not.toBeNull();
    expect(EvseId.parse("+49*810*12345678901234567890123456789012")).not.toBeNull();
    expect(EvseId.parse("+49*810*123456789012345678901234567890123")).toBeNull();
  });

  it("rejects mixed ISO and DIN combinations", () => {
    expect(() => EvseId.fromParts("+31", "ABC", "840*6487")).toThrow(TypeError);
    expect(() => EvseId.fromParts("+31", "745", "E840*6487")).toThrow(TypeError);
    expect(() => EvseId.fromParts("+31", "745", "840*6487E")).toThrow(TypeError);
  });

  it("is case insensitive", () => {
    expect(EvseId.fromParts("Nl", "tnM", "E000122045").toString()).toBe(
      EvseId.fromParts("NL", "TNM", "E000122045").toString(),
    );
  });

  it("supports strict creation by parts", () => {
    expect(EvseId.fromParts("NL", "TNM", "840*6487").toString()).toBe("NL*TNM*E840*6487");
    // A power outlet id starting with E keeps it: the E type marker is added on rendering only
    // (Scala EvseIdSpec "Accept valid combination of ISO parameters").
    const leadingE = EvseIdIso.fromParts("NL", "TNM", "E840*6487");
    expect(leadingE.powerOutletId).toBe("E840*6487");
    expect(leadingE.toString()).toBe("NL*TNM*EE840*6487");
    expect(EvseId.fromParts("NL", "TNM", "E840*6487").powerOutletId).toBe("E840*6487");
    expect(EvseIdIso.parseStrict("NL*TNM*EE840*6487")).toStrictEqual(leadingE);
    expect(EvseId.fromParts("+31", "745", "840*6487").toString()).toBe("+31*745*840*6487");
    expect(() => EvseId.fromParts("+31", "ABC", "840*6487")).toThrow(TypeError);
  });

  it("supports ISO helper behavior", () => {
    const iso = EvseIdIso.parseStrict("NL*TNM*E840*6487");
    expect(iso.toCompactString()).toBe("NLTNME8406487");
    expect(iso.partyId.toCompactString()).toBe("NLTNM");
  });

  it("rejects parsing a DIN string as ISO and an ISO string as DIN", () => {
    expect(EvseIdIso.parse("+49*810*000*438")).toBeNull();
    expect(EvseIdDin.parse("DE*AB7*E840*6487")).toBeNull();
  });

  it("exposes DIN constructor", () => {
    expect(EvseIdDin.fromParts("31", "745", "840*6487").toString()).toBe("+31*745*840*6487");
  });

  // The first E after the operator is the id type; a power outlet id may itself start with E,
  // so a doubled E names a different EVSE (#108).
  it.each([
    ["IE*EPO*EEP7057*1", "EP7057*1", "IEEPOEEP70571"],
    ["IE*EPO*EP7057*1", "P7057*1", "IEEPOEP70571"],
    ["FR*55C*EEFR45360", "EFR45360", "FR55CEEFR45360"],
    ["FR*55C*EFR45360", "FR45360", "FR55CEFR45360"],
    ["IEEPOEEP70571", "EP70571", "IEEPOEEP70571"],
    ["ie*epo*eep7057*1", "EP7057*1", "IEEPOEEP70571"],
  ])("keeps the power outlet id of %s whole", (raw, powerOutletId, compact) => {
    const strict = EvseIdIso.parseStrict(raw);
    expect([strict.powerOutletId, strict.toCompactString()]).toStrictEqual([
      powerOutletId,
      compact,
    ]);
    const generic = EvseId.parse(raw);
    expect(generic).toBeInstanceOf(EvseIdIso);
    expect([generic?.powerOutletId, (generic as EvseIdIso).toCompactString()]).toStrictEqual([
      powerOutletId,
      compact,
    ]);
  });

  it("keeps ids that differ only by a doubled E apart", () => {
    const compact = (raw: string): string => EvseIdIso.parseStrict(raw).toCompactString();
    expect(compact("IE*EPO*EEP7057*1")).not.toBe(compact("IE*EPO*EP7057*1"));
    expect(compact("FR*55C*EEFR45360")).not.toBe(compact("FR*55C*EFR45360"));
  });
});
