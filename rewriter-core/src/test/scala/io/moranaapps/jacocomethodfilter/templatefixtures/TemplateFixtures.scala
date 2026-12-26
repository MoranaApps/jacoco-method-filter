package io.moranaapps.jacocomethodfilter.templatefixtures

// Compiled classes scanned by RulesTemplateSpec. Do not add lambdas or default arguments to
// the hand-written classes: the template excludes those on purpose.

/** Hand-written methods that share their names with generated ones. */
class HandWritten(val id: Int) {
  def name: String = if (id > 0) "positive" else "other"
  def groups: Int = id + 1
  def optionalAttributes: Int = id + 2
  def apply(i: Int): Int = if (i > id) i else id
  def unapply(i: Int): Option[Int] = if (i > id) Some(i) else None
  def copy(i: Int): HandWritten = new HandWritten(id + i)
  def tupled: Int = id * 2
  def curried: Int = id * 3
  def andThen(f: Int => Int): Int => Int = if (id > 0) f else null
  def compose(f: Int => Int): Int => Int = if (id > 0) f else null
  def writeReplace(): AnyRef = if (id > 0) this else null
  def readResolve(): AnyRef = if (id > 0) this else null
  def productElement(name: String): Int = name.length + id
  override def equals(o: Any): Boolean = o match {
    case h: HandWritten => h.id == id
    case _              => false
  }
  override def hashCode: Int = 31 * id
  override def toString: String = if (id > 0) "+" + id else "" + id
}

/** Nested and companion-like classes have `$` in their bytecode names. */
object HandWrittenObject {
  class Nested(val id: Int) {
    def apply(i: Int): Int = if (i > id) i else id
    def unapply(i: Int): Option[Int] = if (i > id) Some(i) else None
    override def toString: String = if (id > 0) "+" + id else "" + id
  }
  def apply(i: Int): Int = if (i > 0) i else 0
  def unapply(i: Int): Option[Int] = if (i > 0) Some(i) else None
  def copy(i: Int): Int = i + 1
  override def toString: String = "hand-written".trim
}

class HandWrittenValue(val id: Int) extends AnyVal {
  def copy(i: Int): Int = id + i
  override def toString: String = if (id > 0) "+" + id else "" + id
}

case class OneField(a: Int)
case class TwoFields(a: Int, b: String = "x")
