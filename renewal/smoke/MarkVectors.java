package ru.natro.renewallab;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

/** Build mock XML, DER and BER records with the test data used by Android. */
public final class MarkVectors {
    public static void main(String[] args) throws Exception {
        Path dir=Paths.get(args[0]);
        for (int i=0; i<128; i++) {
            String suffix = i%2==0 ? "" : "."+InventoryTest.TEAM;
            String bundle=InventoryTest.NAME+suffix;
            byte[] data=InventoryTest.blob(bundle,InventoryTest.TEAM,
                    "2026-12-22T12:34:56Z","case-"+i);
            if (i%3!=0) data=ProfilesTest.cms(data,i%3==2);
            Profiles.Report profiles=Profiles.inspect(Collections.singletonList(data));
            Inventory item=Inventory.from(profiles,"OK"+InventoryTest.row(bundle,InventoryTest.TEAM));
            String tag=InventoryTest.mark(data);
            if (!item.display().contains(tag) || !item.compare(tag).contains("15:34:56 МСК"))
                throw new AssertionError("vector "+i);
            Files.write(dir.resolve(i+".bin"),data);
            Files.write(dir.resolve(i+".txt"),tag.getBytes(StandardCharsets.US_ASCII));
        }
    }
}
