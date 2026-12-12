package app.template.patches.chatgpt
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.patch

/** Exact-version OkHttp DNS handling; not a global DNS or leak guarantee. */
val proxyDnsPatch = patch(name="Internal test: restrict OkHttp DNS",default=false) {
 compatibleWith(target)
 dependsOn(prepareXray)
 execute {
  for (type in listOf("Lrzw;", "Lkr50;")) {
   Fingerprint(definingClass=type,name="a",returnType="Ljava/util/List;",parameters=listOf("Ljava/lang/String;"))
    .method.addInstructions(0,"""
     invoke-static {p1}, Lapp/template/extension/LocalProxyDns;->resolve(Ljava/lang/String;)Ljava/util/List;
     move-result-object v0
     return-object v0
    """)
  }
  Fingerprint(definingClass="Lj0x;",name="c",returnType="Ljava/lang/Object;",parameters=listOf("Lywp;"))
   .method.addInstructions(0,"sget-object v0, Lq111;->a:Lq111;\nreturn-object v0")
 }
}
