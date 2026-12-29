.class public Lcom/fiistudio/fiinote/mod/IndexMerge;
.super Ljava/lang/Object;
.source "IndexMerge.java"


# direct methods
# build(id, created, flags, text) -> 一条完整记录字节(modified=0 未修改, eff=created)。布局见补丁文档第四节
.method static build(Ljava/lang/String;JILjava/lang/String;)[B
    .locals 6

    new-instance v0, Ljava/io/ByteArrayOutputStream;

    invoke-direct {v0}, Ljava/io/ByteArrayOutputStream;-><init>()V

    const/4 v1, 0x1

    invoke-virtual {v0, v1}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-virtual {p0}, Ljava/lang/String;->length()I

    move-result v1

    invoke-virtual {v0, v1}, Ljava/io/ByteArrayOutputStream;->write(I)V

    const-string v1, "UTF-8"

    invoke-virtual {p0, v1}, Ljava/lang/String;->getBytes(Ljava/lang/String;)[B

    move-result-object v1

    invoke-virtual {v0, v1}, Ljava/io/ByteArrayOutputStream;->write([B)V

    const/4 v2, 0x0

    :z5
    const/4 v3, 0x5

    if-ge v2, v3, :z5done

    const/4 v3, 0x0

    invoke-virtual {v0, v3}, Ljava/io/ByteArrayOutputStream;->write(I)V

    add-int/lit8 v2, v2, 0x1

    goto :z5

    :z5done
    invoke-static {v0, p1, p2}, Lcom/fiistudio/fiinote/mod/IndexMerge;->w48(Ljava/io/ByteArrayOutputStream;J)V

    const/4 v2, 0x0

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    const-wide/16 v4, 0x0

    invoke-static {v0, v4, v5}, Lcom/fiistudio/fiinote/mod/IndexMerge;->w48(Ljava/io/ByteArrayOutputStream;J)V

    shr-int/lit8 v2, p3, 0x8

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    and-int/lit16 v2, p3, 0xff

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-static {v0, p4}, Lcom/fiistudio/fiinote/mod/IndexMerge;->wStr(Ljava/io/ByteArrayOutputStream;Ljava/lang/String;)V

    const-string v1, "##notes/##unfiled"

    invoke-static {v0, v1}, Lcom/fiistudio/fiinote/mod/IndexMerge;->wStr(Ljava/io/ByteArrayOutputStream;Ljava/lang/String;)V

    const/4 v2, 0x1

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    const/4 v2, 0x0

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-virtual {v0, v2}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-static {v0, p1, p2}, Lcom/fiistudio/fiinote/mod/IndexMerge;->w48(Ljava/io/ByteArrayOutputStream;J)V

    const/4 v2, 0x0

    :z10
    const/16 v3, 0xa

    if-ge v2, v3, :z10done

    const/4 v3, 0x0

    invoke-virtual {v0, v3}, Ljava/io/ByteArrayOutputStream;->write(I)V

    add-int/lit8 v2, v2, 0x1

    goto :z10

    :z10done
    invoke-static {v0, p1, p2}, Lcom/fiistudio/fiinote/mod/IndexMerge;->w48(Ljava/io/ByteArrayOutputStream;J)V

    invoke-virtual {v0}, Ljava/io/ByteArrayOutputStream;->toByteArray()[B

    move-result-object v0

    return-object v0
.end method

# join(a, a0, a1, m, b, b0, b1) -> a[a0..a1) + m + b[b0..b1)
.method static join([BII[B[BII)[B
    .locals 5

    sub-int v3, p2, p1

    array-length v4, p3

    sub-int v2, p6, p5

    add-int/2addr v3, v4

    add-int/2addr v3, v2

    new-array v0, v3, [B

    const/4 v4, 0x0

    sub-int v3, p2, p1

    invoke-static {p0, p1, v0, v4, v3}, Ljava/lang/System;->arraycopy(Ljava/lang/Object;ILjava/lang/Object;II)V

    add-int/2addr v4, v3

    const/4 v1, 0x0

    array-length v3, p3

    invoke-static {p3, v1, v0, v4, v3}, Ljava/lang/System;->arraycopy(Ljava/lang/Object;ILjava/lang/Object;II)V

    add-int/2addr v4, v3

    sub-int v3, p6, p5

    invoke-static {p4, p5, v0, v4, v3}, Ljava/lang/System;->arraycopy(Ljava/lang/Object;ILjava/lang/Object;II)V

    return-object v0
.end method

# mergeAdd(notesDir, id, preview) -> id ; 先备份 index.nti.bak, 再在尾部 21 字节前插入新记录, 计数+1
.method public static mergeAdd(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;
    .locals 10
    .annotation system Ldalvik/annotation/Throws;
        value = { Ljava/lang/Exception; }
    .end annotation

    new-instance v0, Ljava/io/File;

    const-string v9, "index.nti"

    invoke-direct {v0, p0, v9}, Ljava/io/File;-><init>(Ljava/lang/String;Ljava/lang/String;)V

    invoke-static {v0}, Lcom/fiistudio/fiinote/mod/IndexMerge;->readFile(Ljava/io/File;)[B

    move-result-object v1

    new-instance v8, Ljava/io/File;

    const-string v9, "index.nti.bak"

    invoke-direct {v8, p0, v9}, Ljava/io/File;-><init>(Ljava/lang/String;Ljava/lang/String;)V

    invoke-static {v8, v1}, Lcom/fiistudio/fiinote/mod/IndexMerge;->writeFile(Ljava/io/File;[B)V

    const/4 v9, 0x6

    aget-byte v2, v1, v9

    and-int/lit16 v2, v2, 0xff

    move v9, v2

    invoke-static {}, Ljava/lang/System;->currentTimeMillis()J

    move-result-wide v3

    const/4 v6, 0x0

    invoke-static {p1, v3, v4, v6, p2}, Lcom/fiistudio/fiinote/mod/IndexMerge;->build(Ljava/lang/String;JILjava/lang/String;)[B

    move-result-object v5

    if-nez v9, :nonempty

    move-object v2, v1

    const/4 v3, 0x0

    const/4 v4, 0x7

    move-object v6, v1

    const/4 v7, 0x7

    array-length v8, v1

    add-int/lit8 v8, v8, -0x7

    invoke-static/range {v2 .. v8}, Lcom/fiistudio/fiinote/mod/IndexMerge;->join([BII[B[BII)[B

    move-result-object v6

    const/4 v2, 0x1

    int-to-byte v2, v2

    const/4 v7, 0x6

    aput-byte v2, v6, v7

    goto :write

    :nonempty
    array-length v4, v1

    add-int/lit8 v4, v4, -0x15

    move-object v2, v1

    const/4 v3, 0x0

    move-object v6, v1

    move v7, v4

    const/16 v8, 0x15

    invoke-static/range {v2 .. v8}, Lcom/fiistudio/fiinote/mod/IndexMerge;->join([BII[B[BII)[B

    move-result-object v6

    add-int/lit8 v2, v9, 0x1

    int-to-byte v2, v2

    const/4 v7, 0x6

    aput-byte v2, v6, v7

    :write
    invoke-static {v0, v6}, Lcom/fiistudio/fiinote/mod/IndexMerge;->writeFile(Ljava/io/File;[B)V

    return-object p1
.end method

# newId() -> 26 位小写 base32 随机 id(字母表 a-z2-7, 与 FiiNote 现有笔记 id 同款)
.method public static newId()Ljava/lang/String;
    .locals 5

    new-instance v0, Ljava/lang/StringBuilder;

    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V

    new-instance v1, Ljava/security/SecureRandom;

    invoke-direct {v1}, Ljava/security/SecureRandom;-><init>()V

    const-string v2, "abcdefghijklmnopqrstuvwxyz234567"

    const/4 v3, 0x0

    :loop
    const/16 v4, 0x1a

    if-ge v3, v4, :done

    const/16 v4, 0x20

    invoke-virtual {v1, v4}, Ljava/security/SecureRandom;->nextInt(I)I

    move-result v4

    invoke-virtual {v2, v4}, Ljava/lang/String;->charAt(I)C

    move-result v4

    invoke-virtual {v0, v4}, Ljava/lang/StringBuilder;->append(C)Ljava/lang/StringBuilder;

    add-int/lit8 v3, v3, 0x1

    goto :loop

    :done
    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    return-object v0
.end method

# readFile(f) -> 全部字节
.method static readFile(Ljava/io/File;)[B
    .locals 4
    .annotation system Ldalvik/annotation/Throws;
        value = { Ljava/io/IOException; }
    .end annotation

    new-instance v0, Ljava/io/DataInputStream;

    new-instance v1, Ljava/io/FileInputStream;

    invoke-direct {v1, p0}, Ljava/io/FileInputStream;-><init>(Ljava/io/File;)V

    invoke-direct {v0, v1}, Ljava/io/DataInputStream;-><init>(Ljava/io/InputStream;)V

    invoke-virtual {p0}, Ljava/io/File;->length()J

    move-result-wide v1

    long-to-int v1, v1

    new-array v2, v1, [B

    invoke-virtual {v0, v2}, Ljava/io/DataInputStream;->readFully([B)V

    invoke-virtual {v0}, Ljava/io/DataInputStream;->close()V

    return-object v2
.end method

# w48(bo, v) -> 6 字节大端毫秒(时间 <2^48, 高两字节恒 0 省略)
.method static w48(Ljava/io/ByteArrayOutputStream;J)V
    .locals 4

    const/4 v0, 0x5

    :loop
    mul-int/lit8 v3, v0, 0x8

    shr-long v1, p1, v3

    const-wide/16 v3, 0xff

    and-long/2addr v1, v3

    long-to-int v3, v1

    invoke-virtual {p0, v3}, Ljava/io/ByteArrayOutputStream;->write(I)V

    add-int/lit8 v0, v0, -0x1

    if-gez v0, :loop

    return-void
.end method

# writeFile(f, bytes)
.method static writeFile(Ljava/io/File;[B)V
    .locals 2
    .annotation system Ldalvik/annotation/Throws;
        value = { Ljava/io/IOException; }
    .end annotation

    new-instance v0, Ljava/io/FileOutputStream;

    invoke-direct {v0, p0}, Ljava/io/FileOutputStream;-><init>(Ljava/io/File;)V

    invoke-virtual {v0, p1}, Ljava/io/FileOutputStream;->write([B)V

    invoke-virtual {v0}, Ljava/io/FileOutputStream;->close()V

    return-void
.end method

# wStr(bo, s) -> 00 <len:1> <UTF-8 截到 255 字节且不切半个字符>
.method static wStr(Ljava/io/ByteArrayOutputStream;Ljava/lang/String;)V
    .locals 6
    .annotation system Ldalvik/annotation/Throws;
        value = { Ljava/io/UnsupportedEncodingException; }
    .end annotation

    const-string v0, "UTF-8"

    invoke-virtual {p1, v0}, Ljava/lang/String;->getBytes(Ljava/lang/String;)[B

    move-result-object v0

    move-object v2, v0

    array-length v1, v0

    const/16 v3, 0xff

    if-le v1, v3, :ok

    const/16 v1, 0xff

    aget-byte v3, v0, v1

    and-int/lit16 v3, v3, 0xff

    and-int/lit16 v3, v3, 0xc0

    const/16 v4, 0x80

    if-ne v3, v4, :trunc

    :back
    add-int/lit8 v4, v1, -0x1

    aget-byte v3, v0, v4

    and-int/lit16 v3, v3, 0xff

    and-int/lit16 v3, v3, 0xc0

    const/16 v5, 0x80

    if-ne v3, v5, :drop

    add-int/lit8 v1, v1, -0x1

    goto :back

    :drop
    if-lez v1, :trunc

    add-int/lit8 v1, v1, -0x1

    :trunc
    invoke-static {v0, v1}, Ljava/util/Arrays;->copyOf([BI)[B

    move-result-object v2

    :ok
    const/4 v3, 0x0

    invoke-virtual {p0, v3}, Ljava/io/ByteArrayOutputStream;->write(I)V

    array-length v3, v2

    invoke-virtual {p0, v3}, Ljava/io/ByteArrayOutputStream;->write(I)V

    invoke-virtual {p0, v2}, Ljava/io/ByteArrayOutputStream;->write([B)V

    return-void
.end method
