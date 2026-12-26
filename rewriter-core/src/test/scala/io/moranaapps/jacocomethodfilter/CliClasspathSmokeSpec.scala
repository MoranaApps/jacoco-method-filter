package io.moranaapps.jacocomethodfilter

import org.scalatest.funsuite.AnyFunSuite

import java.io.File
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path}
import java.util.jar.JarFile
import javax.xml.parsers.DocumentBuilderFactory
import scala.sys.process._

/**
 * Smoke test: the CLI must run with only the core JAR and the dependencies declared
 * in its POM (issue #91).
 *
 * `build.sbt` builds the JAR and the POM before the tests and passes their paths as
 * system properties. A missing JAR is a failure, never a skipped test.
 */
class CliClasspathSmokeSpec extends AnyFunSuite {

  private def prop(name: String): String =
    sys.props.getOrElse(name, fail(s"System property $name is not set; run this spec with sbt."))

  private def coreJar: File = new File(prop("jmf.test.coreJar"))

  /** File names (`artifactId-version.jar`) of the dependencies in the published POM. */
  private def pomDependencies: Seq[String] = {
    val pom  = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new File(prop("jmf.test.corePom")))
    val deps = pom.getElementsByTagName("dependency")
    (0 until deps.getLength).map { i =>
      val dep = deps.item(i).asInstanceOf[org.w3c.dom.Element]
      def text(tag: String): String = dep.getElementsByTagName(tag).item(0).getTextContent.trim
      s"${text("artifactId")}-${text("version")}.jar"
    }
  }

  private def publishedClasspath: String = {
    val resolved = prop("jmf.test.runtimeDeps").split(File.pathSeparator).toSeq.map(new File(_))
    val deps = pomDependencies.map { name =>
      resolved.find(_.getName == name).getOrElse(fail(s"$name is in the POM but was not resolved: $resolved"))
    }
    (coreJar +: deps).map(_.getAbsolutePath).mkString(File.pathSeparator)
  }

  private def runCli(args: String*): (Int, String) = {
    val java   = Seq(sys.props("java.home"), "bin", "java").mkString(File.separator)
    val output = new StringBuffer
    val log    = ProcessLogger { line => output.append(line).append("\n"); () }
    val exit   = Process(
      Seq(java, "-cp", publishedClasspath, "io.moranaapps.jacocomethodfilter.CoverageRewriter") ++ args
    ).!(log)
    (exit, output.toString)
  }

  /** A directory with one real class file, and a rules file that matches all its methods. */
  private def withInput(body: (Path, Path, Path) => Unit): Unit = {
    val root  = Files.createTempDirectory("jmf-smoke")
    val entry = "io/moranaapps/jacocomethodfilter/Glob.class"
    try {
      val in     = root.resolve("in")
      val target = in.resolve(entry)
      Files.createDirectories(target.getParent)
      val stream = getClass.getClassLoader.getResourceAsStream(entry)
      try Files.copy(stream, target) finally stream.close()
      val rules = root.resolve("rules.txt")
      Files.write(rules, "*#*(*) id:all\n".getBytes(UTF_8))
      body(in, root.resolve("out"), rules)
    } finally deleteRecursively(root.toFile)
  }

  private def deleteRecursively(f: File): Unit = {
    Option(f.listFiles()).foreach(_.foreach(deleteRecursively))
    f.delete()
    ()
  }

  test("published POM declares only scala-library and scopt") {
    val names = pomDependencies.map(_.takeWhile(c => c != '-' && c != '_')).sorted
    assert(names === Seq("scala", "scopt"), s"POM dependencies: $pomDependencies")
  }

  test("core JAR contains ASM only in its shaded package") {
    val jar = new JarFile(coreJar)
    try {
      assert(jar.getEntry("jmf/shaded/asm/ClassVisitor.class") != null, s"no shaded ASM in $coreJar")
      assert(jar.getEntry("org/objectweb/asm/ClassVisitor.class") == null, s"unshaded ASM in $coreJar")
    } finally jar.close()
  }

  test("CLI prints usage and exits 2 with no args") {
    val (exit, output) = runCli()
    assert(exit === 2, output)
    assert(output.contains("--in") || output.contains("Usage"), output)
  }

  // The usage test does not load ASM classes, so rewrite and verify must run as well.
  test("CLI rewrites a class") {
    withInput { (in, out, rules) =>
      val (exit, output) = runCli("--in", in.toString, "--out", out.toString, "--local-rules", rules.toString)
      assert(exit === 0, output)
      val rewritten = out.resolve("io/moranaapps/jacocomethodfilter/Glob.class")
      assert(new String(Files.readAllBytes(rewritten), "ISO-8859-1").contains("CoverageGenerated"), output)
    }
  }

  test("CLI verifies a class") {
    withInput { (in, _, rules) =>
      val (exit, output) = runCli("--verify", "--in", in.toString, "--local-rules", rules.toString)
      assert(exit === 0, output)
      assert(output.contains("Glob"), output)
    }
  }
}
