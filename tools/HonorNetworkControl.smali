.class public LHonorNetworkControl;
.super Ljava/lang/Object;

.method public constructor <init>()V
    .registers 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method private static service(Ljava/lang/String;)Landroid/os/IBinder;
    .registers 6
    const-string v0, "android.os.ServiceManager"
    invoke-static {v0}, Ljava/lang/Class;->forName(Ljava/lang/String;)Ljava/lang/Class;
    move-result-object v0
    const/4 v1, 0x1
    new-array v2, v1, [Ljava/lang/Class;
    const/4 v3, 0x0
    const-class v4, Ljava/lang/String;
    aput-object v4, v2, v3
    const-string v4, "getService"
    invoke-virtual {v0, v4, v2}, Ljava/lang/Class;->getMethod(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;
    move-result-object v0
    new-array v1, v1, [Ljava/lang/Object;
    aput-object p0, v1, v3
    const/4 v2, 0x0
    invoke-virtual {v0, v2, v1}, Ljava/lang/reflect/Method;->invoke(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Landroid/os/IBinder;
    if-eqz v0, :not_found
    return-object v0
    :not_found
    new-instance v0, Ljava/lang/IllegalStateException;
    const-string v1, "Service not found"
    invoke-direct {v0, v1}, Ljava/lang/IllegalStateException;-><init>(Ljava/lang/String;)V
    throw v0
.end method

.method private static inspect(I)Z
    .registers 6
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v0
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v1
    :try_start
    invoke-virtual {v0, p0}, Landroid/os/Parcel;->writeInt(I)V
    const/4 v2, 0x0
    invoke-virtual {v0, v2}, Landroid/os/Parcel;->writeInt(I)V
    const-string v3, "netpolicy"
    invoke-static {v3}, LHonorNetworkControl;->service(Ljava/lang/String;)Landroid/os/IBinder;
    move-result-object v3
    const/16 v4, 0x3eb
    invoke-interface {v3, v4, v0, v1, v2}, Landroid/os/IBinder;->transact(ILandroid/os/Parcel;Landroid/os/Parcel;I)Z
    move-result v2
    if-eqz v2, :err
    invoke-virtual {v1}, Landroid/os/Parcel;->readException()V
    invoke-virtual {v1}, Landroid/os/Parcel;->readBoolean()Z
    move-result v2
    :try_end
    .catchall {:try_start .. :try_end} :finally_lbl
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    return v2
    :err
    :try_start2
    new-instance v2, Ljava/lang/IllegalStateException;
    const-string v3, "Unsupported netpolicy 1003"
    invoke-direct {v2, v3}, Ljava/lang/IllegalStateException;-><init>(Ljava/lang/String;)V
    throw v2
    :try_end2
    .catchall {:try_start2 .. :try_end2} :finally_lbl
    :finally_lbl
    move-exception v2
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    throw v2
.end method

.method private static probe(I)I
    .registers 6
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v0
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v1
    :try_start
    invoke-virtual {v0, p0}, Landroid/os/Parcel;->writeInt(I)V
    const-string v2, "netpolicy"
    invoke-static {v2}, LHonorNetworkControl;->service(Ljava/lang/String;)Landroid/os/IBinder;
    move-result-object v2
    const/16 v3, 0x3ec
    const/4 v4, 0x0
    invoke-interface {v2, v3, v0, v1, v4}, Landroid/os/IBinder;->transact(ILandroid/os/Parcel;Landroid/os/Parcel;I)Z
    move-result v2
    if-eqz v2, :err
    invoke-virtual {v1}, Landroid/os/Parcel;->readException()V
    invoke-virtual {v1}, Landroid/os/Parcel;->readInt()I
    move-result v2
    :try_end
    .catchall {:try_start .. :try_end} :finally_lbl
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    return v2
    :err
    :try_start2
    new-instance v2, Ljava/lang/IllegalStateException;
    const-string v3, "Unsupported netpolicy 1004"
    invoke-direct {v2, v3}, Ljava/lang/IllegalStateException;-><init>(Ljava/lang/String;)V
    throw v2
    :try_end2
    .catchall {:try_start2 .. :try_end2} :finally_lbl
    :finally_lbl
    move-exception v2
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    throw v2
.end method

.method private static change(Ljava/lang/String;III)Z
    .registers 10
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v0
    invoke-static {}, Landroid/os/Parcel;->obtain()Landroid/os/Parcel;
    move-result-object v1
    :try_start
    const-string v2, "network_management"
    invoke-virtual {v2, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :no_tok
    const-string v2, "android.os.INetworkManagementService"
    invoke-virtual {v0, v2}, Landroid/os/Parcel;->writeInterfaceToken(Ljava/lang/String;)V
    :no_tok
    const/4 v2, 0x1
    invoke-virtual {v0, v2}, Landroid/os/Parcel;->writeInt(I)V
    new-array v3, v2, [I
    const/4 v4, 0x0
    aput p2, v3, v4
    invoke-virtual {v0, v3}, Landroid/os/Parcel;->writeIntArray([I)V
    new-array v3, v2, [I
    aput p3, v3, v4
    invoke-virtual {v0, v3}, Landroid/os/Parcel;->writeIntArray([I)V
    invoke-static {p0}, LHonorNetworkControl;->service(Ljava/lang/String;)Landroid/os/IBinder;
    move-result-object v3
    invoke-interface {v3, p1, v0, v1, v4}, Landroid/os/IBinder;->transact(ILandroid/os/Parcel;Landroid/os/Parcel;I)Z
    move-result v3
    if-eqz v3, :err
    invoke-virtual {v1}, Landroid/os/Parcel;->readException()V
    invoke-virtual {v1}, Landroid/os/Parcel;->readInt()I
    move-result v3
    if-eqz v3, :ret_false
    goto :ret_done
    :ret_false
    const/4 v2, 0x0
    :ret_done
    :try_end
    .catchall {:try_start .. :try_end} :finally_lbl
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    return v2
    :err
    :try_start2
    new-instance v2, Ljava/lang/IllegalStateException;
    const-string v3, "Unsupported change transact"
    invoke-direct {v2, v3}, Ljava/lang/IllegalStateException;-><init>(Ljava/lang/String;)V
    throw v2
    :try_end2
    .catchall {:try_start2 .. :try_end2} :finally_lbl
    :finally_lbl
    move-exception v2
    invoke-virtual {v0}, Landroid/os/Parcel;->recycle()V
    invoke-virtual {v1}, Landroid/os/Parcel;->recycle()V
    throw v2
.end method

.method public static main([Ljava/lang/String;)V
    .registers 9
    invoke-static {}, Landroid/os/Process;->myUid()I
    move-result v0
    if-eqz v0, :uid_ok
    const/16 v1, 0x3e8
    if-ne v0, v1, :bad_uid
    :uid_ok
    array-length v1, p0
    const/4 v2, 0x2
    if-ne v1, v2, :bad_args
    const/4 v1, 0x0
    aget-object v1, p0, v1
    const/4 v3, 0x1
    aget-object v4, p0, v3
    invoke-static {v4}, Ljava/lang/Integer;->parseInt(Ljava/lang/String;)I
    move-result v4

    const/16 v5, 0x2710
    if-lt v4, v5, :bad_args

    sget-object v5, Ljava/lang/System;->out:Ljava/io/PrintStream;
    new-instance v6, Ljava/lang/StringBuilder;
    invoke-direct {v6}, Ljava/lang/StringBuilder;-><init>()V
    const-string v7, "callerUid="
    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v6, v0}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v7, " targetUid="
    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v6, v4}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v6
    invoke-virtual {v5, v6}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V

    const-string v5, "probe"
    invoke-virtual {v5, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v5
    if-eqz v5, :not_probe
    invoke-static {v4}, LHonorNetworkControl;->probe(I)I
    move-result v5
    sget-object v6, Ljava/lang/System;->out:Ljava/io/PrintStream;
    new-instance v7, Ljava/lang/StringBuilder;
    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "ActiveNetworkForUid("
    invoke-virtual {v7, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v7, v4}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    const-string v2, ")="
    invoke-virtual {v7, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {v7}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v6, v2}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V
    return-void

    :not_probe
    invoke-static {v4}, LHonorNetworkControl;->inspect(I)Z
    move-result v5
    sget-object v6, Ljava/lang/System;->out:Ljava/io/PrintStream;
    new-instance v7, Ljava/lang/StringBuilder;
    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "Before restricted="
    invoke-virtual {v7, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    invoke-virtual {v7}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v6, v2}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V

    const-string v2, "inspect"
    invoke-virtual {v2, v1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :do_action
    return-void

    :do_action
    const-string v2, "-policy"
    invoke-virtual {v1, v2}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z
    move-result v2
    const-string v5, "-packets"
    invoke-virtual {v1, v5}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z
    move-result v5
    if-nez v2, :type_ok
    if-eqz v5, :bad_args
    :type_ok
    const-string v6, "allow-"
    invoke-virtual {v1, v6}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
    move-result v6
    const-string v7, "deny-"
    invoke-virtual {v1, v7}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
    move-result v7
    if-nez v6, :verb_ok
    if-eqz v7, :bad_args
    :verb_ok
    if-eqz v2, :chk_pkt
    const/16 v7, 0x3e8
    if-ne v0, v7, :bad_uid
    :chk_pkt
    if-eqz v5, :sel_val
    if-nez v0, :bad_uid
    :sel_val
    if-eqz v6, :set_deny
    goto :got_val
    :set_deny
    const/4 v3, 0x2
    :got_val
    if-eqz v2, :use_nm
    const-string v5, "netpolicy"
    const/16 v6, 0x3ea
    goto :call_change
    :use_nm
    const-string v5, "network_management"
    const/16 v6, 0x457
    :call_change
    invoke-static {v5, v6, v4, v3}, LHonorNetworkControl;->change(Ljava/lang/String;III)Z
    move-result v5
    sget-object v6, Ljava/lang/System;->out:Ljava/io/PrintStream;
    new-instance v7, Ljava/lang/StringBuilder;
    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "accepted="
    invoke-virtual {v7, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    invoke-virtual {v7}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v6, v2}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V

    invoke-static {v4}, LHonorNetworkControl;->inspect(I)Z
    move-result v5
    sget-object v6, Ljava/lang/System;->out:Ljava/io/PrintStream;
    new-instance v7, Ljava/lang/StringBuilder;
    invoke-direct {v7}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "After restricted="
    invoke-virtual {v7, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v7, v5}, Ljava/lang/StringBuilder;->append(Z)Ljava/lang/StringBuilder;
    invoke-virtual {v7}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v6, v2}, Ljava/io/PrintStream;->println(Ljava/lang/String;)V
    return-void

    :bad_uid
    new-instance v0, Ljava/lang/SecurityException;
    const-string v1, "Invalid caller UID"
    invoke-direct {v0, v1}, Ljava/lang/SecurityException;-><init>(Ljava/lang/String;)V
    throw v0

    :bad_args
    new-instance v0, Ljava/lang/IllegalArgumentException;
    const-string v1, "Usage: inspect|probe|allow-policy|allow-packets|deny-policy|deny-packets <uid>"
    invoke-direct {v0, v1}, Ljava/lang/IllegalArgumentException;-><init>(Ljava/lang/String;)V
    throw v0
.end method
