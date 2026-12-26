package io.moranaapps.jacocomethodfilter

import org.objectweb.asm._
import org.scalatest.funsuite.AnyFunSuite

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path}

/** Class files produced by recent JDKs must be readable by the bundled ASM (issue #81).
  *
  * The major version is patched into the class bytes, so these tests run on any JDK. Class files
  * compiled by real JDKs are covered by the `test-*-java-release.sh` integration tests.
  */
class ClassFileVersionSpec extends AnyFunSuite {

  // Java release -> class file major version
  private val releases: Seq[(Int, Int)] = Seq(17 -> 61, 21 -> 65, 25 -> 69, 27 -> 71)

  /** A class `pkg.Sample` with one method, `copy()V`, and the given class file major version. */
  private def classBytes(major: Int): Array[Byte] = {
    val cw = new ClassWriter(0)
    cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "pkg/Sample", null, "java/lang/Object", null)
    val m = cw.visitMethod(Opcodes.ACC_PUBLIC, "copy", "()V", null, null)
    m.visitCode()
    m.visitInsn(Opcodes.RETURN)
    m.visitMaxs(0, 1)
    m.visitEnd()
    cw.visitEnd()
    val bytes = cw.toByteArray
    // Bytes 6-7 hold the major version (big-endian).
    bytes(6) = (major >> 8).toByte
    bytes(7) = major.toByte
    bytes
  }

  private def majorVersion(bytes: Array[Byte]): Int =
    ((bytes(6) & 0xff) << 8) | (bytes(7) & 0xff)

  /** Input directory holding `pkg/Sample.class`, plus a rules file matching its `copy` method. */
  private def fixture(major: Int): (Path, Path) = {
    val in = Files.createTempDirectory("jmf-version-in-")
    Files.createDirectories(in.resolve("pkg"))
    Files.write(in.resolve("pkg/Sample.class"), classBytes(major))
    val rules = Files.createTempFile("jmf-version-rules-", ".txt")
    Files.write(rules, "*#copy(*) id:copy\n".getBytes(StandardCharsets.UTF_8))
    (in, rules)
  }

  releases.foreach { case (release, major) =>
    test(s"rewrite annotates a Java $release class file and keeps major version $major") {
      val (in, rules) = fixture(major)
      val out = Files.createTempDirectory("jmf-version-out-")

      Console.withOut(new ByteArrayOutputStream()) {
        CoverageRewriter.run(CliConfig(in = in, out = Some(out), localRules = Some(rules)), out)
      }

      val rewritten = Files.readAllBytes(out.resolve("pkg/Sample.class"))
      assert(majorVersion(rewritten) == major)
      val text = new String(rewritten, StandardCharsets.ISO_8859_1)
      assert(text.contains(CoverageGenerated.AnnotationDescriptor))
    }

    test(s"verify scans a Java $release class file (major version $major)") {
      val (in, rules) = fixture(major)
      val result = VerifyScanner.scan(in, Rules.load(rules))
      assert(result.classesScanned == 1)
      assert(result.matches.map(_.methodName) == Seq("copy"))
    }
  }
}
