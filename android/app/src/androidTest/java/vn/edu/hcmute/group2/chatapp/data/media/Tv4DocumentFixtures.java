package vn.edu.hcmute.group2.chatapp.data.media;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Small valid synthetic documents, not personal data or downloaded/untrusted archives. */
public final class Tv4DocumentFixtures {
    private Tv4DocumentFixtures() {}
    public static File pdf(File directory) throws Exception {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new java.io.IOException("Fixture directory");
        String stream="BT /F1 18 Tf 28 140 Td (TV4 PDF fixture) Tj ET\n";
        String[] objects={"<< /Type /Catalog /Pages 2 0 R >>",
                "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 300 200] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
                "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
                "<< /Length "+stream.getBytes(StandardCharsets.US_ASCII).length+" >>\nstream\n"+stream+"endstream"};
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();write(bytes,"%PDF-1.4\n");int[] offsets=new int[objects.length];
        for(int i=0;i<objects.length;i++){offsets[i]=bytes.size();write(bytes,(i+1)+" 0 obj\n"+objects[i]+"\nendobj\n");}
        int xref=bytes.size();write(bytes,"xref\n0 6\n0000000000 65535 f \n");
        for(int offset:offsets)write(bytes,String.format(Locale.ROOT,"%010d 00000 n \n",offset));
        write(bytes,"trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n"+xref+"\n%%EOF\n");
        File file=new File(directory,"tv4-external.pdf");
        try(FileOutputStream out=new FileOutputStream(file)){bytes.writeTo(out);out.getFD().sync();}return file;
    }
    public static File zip(File directory) throws Exception {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new java.io.IOException("Fixture directory");
        File file=new File(directory,"tv4-external.zip");
        try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(file))){
            ZipEntry entry=new ZipEntry("tv4-fixture.txt");entry.setTime(0);out.putNextEntry(entry);
            out.write("TV4 ZIP fixture\nNo personal data.\n".getBytes(StandardCharsets.UTF_8));out.closeEntry();
        }return file;
    }
    private static void write(ByteArrayOutputStream out,String text) throws Exception {
        out.write(text.getBytes(StandardCharsets.US_ASCII));
    }
}
