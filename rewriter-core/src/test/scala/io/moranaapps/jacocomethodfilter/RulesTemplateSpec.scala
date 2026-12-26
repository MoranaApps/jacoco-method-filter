package io.moranaapps.jacocomethodfilter

import io.moranaapps.jacocomethodfilter.Compat._
import org.scalatest.funsuite.AnyFunSuite

import java.nio.file.{Files, Path, Paths}

/** Scans real compiled classes with the shipped rules templates (issue #84). */
class RulesTemplateSpec extends AnyFunSuite {

  private val pkg = "io.moranaapps.jacocomethodfilter.templatefixtures"

  private val repoRoot: Path =
    Paths.get(sys.props.getOrElse("jmf.test.repoRoot", fail("jmf.test.repoRoot is not set; run this spec with sbt.")))

  private val sbtTemplate   = repoRoot.resolve("jmf-rules.template.txt")
  private val mavenTemplate = repoRoot.resolve("maven-plugin/src/main/resources/jmf-rules.template.txt")

  private val fixtureClasses: Path =
    Paths.get(getClass.getProtectionDomain.getCodeSource.getLocation.toURI).resolve(pkg.replace('.', '/'))

  /** Names of the excluded methods, per simple class name. */
  private def excluded(template: Path): Map[String, Set[String]] = {
    val result = VerifyScanner.scan(fixtureClasses, Rules.load(template))
    assert(result.classesScanned > 0, s"no fixture classes in $fixtureClasses")
    result.excludedMethods.groupBy(_.fqcn.stripPrefix(pkg + ".")).map { case (c, ms) => c -> ms.map(_.methodName).toSet }
  }

  Seq("sbt" -> sbtTemplate, "Maven" -> mavenTemplate).foreach { case (label, template) =>
    lazy val matched = excluded(template)
    def on(cls: String): Set[String] = matched.getOrElse(cls, Set.empty)

    test(s"$label template: hand-written methods in a plain class are not matched") {
      assert(on("HandWritten") === Set.empty)
    }

    test(s"$label template: hand-written methods in objects and nested classes are not matched") {
      assert(on("HandWrittenObject") === Set.empty)
      assert(on("HandWrittenObject$Nested") === Set.empty)
      assert(on("HandWrittenObject$") -- Set("<init>", "<clinit>") === Set.empty)
    }

    test(s"$label template: hand-written methods in a value class are not matched") {
      // A value class cannot define equals/hashCode, so these two are always generated.
      val generated = Set("equals$extension", "hashCode$extension")
      assert(on("HandWrittenValue") === generated)
      assert(on("HandWrittenValue$") -- Set("<init>", "<clinit>") === generated)
    }

    test(s"$label template: distinguishable case class boilerplate is still matched") {
      val product     = Set("canEqual", "productArity", "productElement", "productPrefix", "productIterator")
      val scala213    = Set("productElementName", "productElementNames")
      val serialHooks = Set("readResolve", "writeReplace")

      assert(on("OneField") -- scala213 === product ++ Set("copy$default$1", "andThen", "compose"))
      assert(on("TwoFields") -- scala213 === product ++
        Set("copy$default$1", "copy$default$2", "apply$default$2", "$lessinit$greater$default$2", "tupled", "curried"))
      assert(on("OneField$").contains("<init>"))
      assert(on("OneField$").intersect(serialHooks).size === 1, "readResolve (2.11/2.12) or writeReplace (2.13)")
    }
  }

  test("sbt and Maven templates differ only in the title line") {
    def body(p: Path): Seq[String] = Files.readAllLines(p).asScala.toVector.drop(1)
    assert(body(sbtTemplate) === body(mavenTemplate))
  }
}
