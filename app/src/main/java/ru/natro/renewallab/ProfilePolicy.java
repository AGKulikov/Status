package ru.natro.renewallab;

import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;
import java.util.regex.Pattern;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Compatibility only. Both payloads must already have passed CMS verification.
 * The reference must come from the currently authenticated phone, never a user file.
 */
final class ProfilePolicy {
    private ProfilePolicy() {}
    private static final Pattern UDID = Pattern.compile("(?:[0-9A-F]{8}-[0-9A-F]{16}|[0-9A-F]{40})");
    private static final Pattern UUID_FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}");
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);

    static String reject(byte[] oldXml, byte[] nextXml, String deviceId, long nowMillis) {
        return reject(oldXml,nextXml,deviceId,nowMillis,null);
    }
    static String reject(byte[] oldXml, byte[] nextXml, String deviceId, long nowMillis, String approvedBundle) {
        try {
            Map<?,?> old = Plist.read(oldXml), next = Plist.read(nextXml);
            if (!development(old,approvedBundle) || !development(next,approvedBundle))
                return "Нужен профиль разработки iOS для выбранного приложения.";
            if (!old.get("TeamIdentifier").equals(next.get("TeamIdentifier"))
                    || !old.get("ApplicationIdentifierPrefix").equals(next.get("ApplicationIdentifierPrefix"))
                    || !old.get("Entitlements").equals(next.get("Entitlements")))
                return "Изменились команда, идентификатор или права приложения.";
            Set<String> before = devices(old), after = devices(next);
            if (deviceId == null || deviceId.isEmpty()) {
                // No UDID from RSD. A profile obtained from the paired device is
                // usable as a reference only when both list the same single device.
                if (before.size()!=1 || !before.equals(after))
                    return "Не удалось однозначно определить iPhone для этого профиля.";
            } else {
                String id = deviceId.toUpperCase(Locale.ROOT);
                if (!UDID.matcher(id).matches() || !before.contains(id) || !after.contains(id))
                    return "Этот iPhone не подтверждён в обоих профилях.";
            }
            if (uuid(old).equals(uuid(next))) return "Повторяется идентификатор прежнего профиля.";
            Instant a = (Instant)old.get("CreationDate"), b = (Instant)next.get("CreationDate");
            Instant x = (Instant)old.get("ExpirationDate"), y = (Instant)next.get("ExpirationDate");
            Instant now = Instant.ofEpochMilli(nowMillis);
            if (!a.isBefore(x) || !b.isBefore(y) || b.isAfter(now) || !now.isBefore(y))
                return "Профиль пока не действует или истёк. Проверьте часы магнитолы.";
            if (!b.isAfter(a) || !y.isAfter(x))
                return "Нужен более свежий профиль с более поздним сроком.";
            Set<ByteBuffer> certificates = certificates(old);
            if (!certificates.equals(certificates(next)))
                return "Набор сертификатов разработчика изменился.";
            if (!activeCertificate(certificates, nowMillis))
                return "Нет действующего сертификата разработчика. Проверьте часы магнитолы.";
            return null;
        } catch (Exception invalid) {
            // Parser and certificate errors can contain personal information.
            return "Поля подписанного профиля не прошли проверку.";
        }
    }

    private static boolean development(Map<?,?> p,String approvedBundle) {
        if (!((List<?>)p.get("Platform")).contains("iOS")
                || (p.containsKey("ProvisionsAllDevices") && !Boolean.FALSE.equals(p.get("ProvisionsAllDevices"))))
            return false;
        String team = singleCode(p.get("TeamIdentifier"));
        String prefix = singleCode(p.get("ApplicationIdentifierPrefix"));
        Map<?,?> ent = (Map<?,?>)p.get("Entitlements");
        String base = prefix + "." + Profiles.TEST;
        Object app = ent.get("application-identifier");
        return (approvedBundle==null ? (base.equals(app) || (base+"."+team).equals(app))
                : Profiles.validBundle(approvedBundle) && (prefix+"."+approvedBundle).equals(app))
                && team.equals(ent.get("com.apple.developer.team-identifier"))
                && Boolean.TRUE.equals(ent.get("get-task-allow"))
                && !Boolean.TRUE.equals(ent.get("beta-reports-active"));
    }

    private static String singleCode(Object obj) {
        List<?> codes = (List<?>)obj;
        require(codes.size()==1);
        String code = (String)codes.get(0);
        require(code.matches("[A-Z0-9]{10}"));
        return code;
    }

    private static String uuid(Map<?,?> p) {
        String text = (String)p.get("UUID");
        require(UUID_FORMAT.matcher(text).matches());
        String id = text.toUpperCase(Locale.ROOT);
        require(!"00000000-0000-0000-0000-000000000000".equals(id));
        return id;
    }

    private static Set<String> devices(Map<?,?> p) {
        Set<String> ids = new HashSet<>();
        for (Object o : (List<?>)p.get("ProvisionedDevices")) {
            String id = ((String)o).toUpperCase(Locale.ROOT);
            require(UDID.matcher(id).matches() && ids.add(id));
        }
        require(!ids.isEmpty());
        return ids;
    }

    private static Set<ByteBuffer> certificates(Map<?,?> p) {
        List<?> list = (List<?>)p.get("DeveloperCertificates");
        require(!list.isEmpty() && list.size()<=32);
        Set<ByteBuffer> values = new HashSet<>();
        for (Object o : list) {
            ByteBuffer der = (ByteBuffer)o;
            require(der.remaining()>0 && der.remaining()<=16384 && values.add(der));
        }
        return values;
    }

    private static boolean activeCertificate(Set<ByteBuffer> certs, long now) throws Exception {
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        boolean active = false;
        for (ByteBuffer der : certs) {
            ByteArrayInputStream in = new ByteArrayInputStream(der.array());
            X509Certificate cert = (X509Certificate)factory.generateCertificate(in);
            require(in.available()==0 && Arrays.equals(cert.getEncoded(),der.array()));
            boolean[] usage = cert.getKeyUsage();
            require(cert.getBasicConstraints()<0 && (usage==null || (usage.length>0 && usage[0])));
            if (cert.getNotBefore().getTime()<=now && now<cert.getNotAfter().getTime()) active=true;
        }
        return active;
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException();
    }

    /** Small typed plist reader. Dict order is irrelevant. Arrays preserve order.
     * Reject unsupported types, nested duplicate keys and declarations before use.
     */
    static final class Plist extends DefaultHandler {
        private static final Pattern DTD = Pattern.compile(
                "<!DOCTYPE\\s+plist\\s+PUBLIC\\s+\"-//Apple//DTD PLIST 1\\.0//EN\"\\s+"
                + "\"https?://www\\.apple\\.com/DTDs/PropertyList-1\\.0\\.dtd\"\\s*>");
        private static final class Frame {
            final String tag;
            final Map<String,Object> dict;
            final List<Object> array;
            final StringBuilder text = new StringBuilder();
            String key;
            Frame(String name) {
                tag=name;
                dict="dict".equals(name)?new HashMap<>():null;
                array="array".equals(name)?new ArrayList<>():null;
            }
        }
        private final Deque<Frame> stack = new ArrayDeque<>();
        private int nodes;
        private Map<String,Object> result;

        static Map<?,?> read(byte[] body) throws Exception {
            require(body.length>0 && body.length<=1024*1024);
            String xml = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            if (xml.startsWith("\ufeff")) xml = xml.substring(1);
            int start = xml.indexOf("<!");
            if (start>=0) {
                java.util.regex.Matcher dtd = DTD.matcher(xml).region(start,xml.length());
                require(start<xml.indexOf("<plist") && dtd.lookingAt());
                xml=xml.substring(0,start)+xml.substring(dtd.end());
            }
            require(!xml.contains("<!") && xml.indexOf(0)<0);
            Plist handler = new Plist();
            SAXParserFactory.newInstance().newSAXParser().parse(
                    new InputSource(new StringReader(xml)), handler);
            require(handler.result!=null && handler.stack.isEmpty());
            return handler.result;
        }

        @Override public InputSource resolveEntity(String pub, String sys) throws SAXException {
            throw new SAXException();
        }
        @Override public void processingInstruction(String target, String data) throws SAXException {
            throw new SAXException();
        }
        @Override public void startElement(String uri,String local,String name,Attributes attrs) {
            require(++nodes<=8192 && stack.size()<32);
            Frame parent = stack.peek();
            if (parent==null) {
                require(name.equals("plist") && result==null);
                require(attrs.getLength()==0 || (attrs.getLength()==1 && "1.0".equals(attrs.getValue("version"))));
            } else {
                require(attrs.getLength()==0);
                if (parent.tag.equals("plist")) require(name.equals("dict") && result==null);
                else if (parent.dict!=null) require((parent.key==null)==name.equals("key"));
                else require(parent.array!=null && !name.equals("key"));
            }
            stack.push(new Frame(name));
        }
        @Override public void characters(char[] data, int offset, int length) {
            Frame f=stack.peek();
            if (f==null || f.dict!=null || f.array!=null || f.tag.equals("plist")) {
                for(int i=offset;i<offset+length;i++) require(Character.isWhitespace(data[i]));
                return;
            }
            int limit=f.tag.equals("data") ? 524288 : 16384;
            require(f.text.length()+length<=limit);
            f.text.append(data,offset,length);
        }
        @Override public void endElement(String uri,String local,String name) {
            Frame f=stack.pop(), parent=stack.peek();
            require(f.tag.equals(name) && f.key==null);
            if (parent==null) { require(result!=null); return; }
            if ("plist".equals(parent.tag)) { result=f.dict; return; }
            String s=f.text.toString();
            Object value;
            switch(name) {
                case "key":
                    require(!s.isEmpty() && s.length()<=512 && !parent.dict.containsKey(s));
                    parent.key=s; return;
                case "string": value=s; break;
                case "dict": value=f.dict; break;
                case "array": value=f.array; break;
                case "true": case "false":
                    require(s.isEmpty()); value=Boolean.valueOf(name); break;
                case "integer": value=Long.valueOf(s); break;
                case "date":
                    require(s.length()==20);
                    LocalDateTime t=LocalDateTime.parse(s,DATE);
                    require(t.getYear()>0);
                    value=t.toInstant(ZoneOffset.UTC); break;
                case "data":
                    String encoded=s.replaceAll("[ \\t\\r\\n]","");
                    byte[] bytes=Base64.getDecoder().decode(encoded);
                    require(Base64.getEncoder().encodeToString(bytes).equals(encoded));
                    value=ByteBuffer.wrap(bytes); break;
                default: throw new IllegalArgumentException();
            }
            if (parent.array!=null) parent.array.add(value);
            else { parent.dict.put(parent.key,value); parent.key=null; }
        }
    }
}
