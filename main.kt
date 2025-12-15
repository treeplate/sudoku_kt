import kotlin.math.*
import kotlin.system.measureTimeMillis

data class SudokuGrid(val values: List<Int?>) {
  init {
    assert(sqrt(values.size.toDouble()) % 1 == 0.0)
    assert(sqrt(sqrt(values.size.toDouble())) % 1 == 0.0)
  }

  val dim = sqrt(values.size.toDouble()).toInt();
  val blockSize = sqrt(dim.toDouble()).toInt();
  
  fun row(n: Int): List<Int?> {
    return values.subList(n*dim, (n+1)*dim)
  }

  fun column(n: Int): List<Int?> {
    return sequence {
      for (index in 0..dim-1) {
        yield(values[n + index * dim])
      }
    }.toList()
  }

  fun block(blx: Int, bly: Int): List<Int?>{
    var squares: MutableList<Int?> = mutableListOf();
    val fullX = blx * blockSize
    val fullY = bly * blockSize
    for (y in fullY..fullY + blockSize - 1) {
      for (x in fullX..fullX + blockSize - 1) {
        squares.add(position(x, y))
      }
    }
    return squares.toList();
  }

  fun position(x: Int, y: Int): Int? = values[x + y * dim]
  
  fun setOfPos(x: Int, y: Int): Set<Int> = setOf(position(x, y)!!)

  fun allowed(x: Int, y: Int, iffilled: (x: Int, y: Int) -> Set<Int> = ::setOfPos): Set<Int> {
    if (position(x, y) != null) {
      return iffilled(x, y)
    }
    var result: Set<Int> = (1..dim).toSet()
    result -= row(y).filterNotNull()
    result -= column(x).filterNotNull()
    result -= block(x / blockSize, y / blockSize).filterNotNull()
    return result
  }
   
  fun verifySet(x: Int, y: Int): Set<Int>{
    val grid = fill(x, y, null)
    var result: Set<Int> = (1..dim).toSet()
    result -= grid.row(y).filterNotNull()
    result -= grid.column(x).filterNotNull()
    result -= grid.block(x / blockSize, y / blockSize).filterNotNull()
    return result
  }
  
  fun verify(): Boolean {
      for (y in 0..dim-1) {
          for (x in 0..dim-1) {
              if (allowed(x, y, ::verifySet) != setOf(position(x, y)))
                  return false
          }
      }
      return true
  }
  
  fun print() {
      for (y in 0..dim-1) {
          println(row(y).map<Int?, String> { it: Int? ->
              if (it == null) "." else it.toString() 
          }.joinToString(separator = ""))
      }
  }

  fun fill(x: Int, y: Int, cell: Int?) : SudokuGrid{
    var temp: MutableList<Int?> = values.toMutableList(); 
    temp[x + y * dim] = cell;
    return copy(values = temp.toList())
  }

  companion object{
    fun fromStrings(rows: List<String>): SudokuGrid {
       var list: MutableList<Int?> = mutableListOf();
       for (row in rows) {
          for(char in row.toList()){
            //print(char.toString());
            if(char.toString() == ".") {
                list.add(null)
            } else {
              list.add(char.toString().toInt())
            }
          }
       }
       return SudokuGrid(list.toList())
    }
  }
}

abstract class SudokuSolver {
  abstract fun solve(grid: SudokuGrid): SudokuGrid
}

class FirstSolver: SudokuSolver() {
  override fun solve(grid: SudokuGrid): SudokuGrid {
    var tempGrid = grid

    while (true) {
      var x = 0
      var y = 0
      var allowed = tempGrid.allowed(x, y)

      // while either there is a number or more than one possible number: 
      while (tempGrid.position(x, y) != null || allowed.size > 1) {
        // move forward
        x++
        if (x >= grid.dim) {
          y++
          x = 0
          if (y >= grid.dim) {
            //we've gone too far
            if(tempGrid.verify()) {
              return tempGrid
            }
            println("Canoot solve")
            return tempGrid
          }
        }
        allowed = tempGrid.allowed(x, y)
      }
      //there is one possible option for this square now
      tempGrid = tempGrid.fill(x, y, tempGrid.allowed(x, y).single())
      //println("\nfilling $x $y with ${tempGrid.position(x, y)}:");
      //tempGrid.print()
    }
  }
}

class SecondSolver: SudokuSolver() {
  override fun solve(grid: SudokuGrid): SudokuGrid {
    var pencilMarks = List(grid.dim * grid.dim) { mutableSetOf<Int>() }
    //fill pencilMarks
    for (y in 0..grid.dim-1) {
      for (x in 0..grid.dim-1) {
        pencilMarks[x + y*grid.dim].addAll(grid.allowed(x, y))
      }
    }

    var grid = grid
    
    loop@ while (true) {
      var minOptions: Int = grid.dim
      for (y in 0..grid.dim-1) {
        for (x in 0..grid.dim-1) {
          if (grid.position(x, y) != null)
            continue
          val marks = pencilMarks[x + y*grid.dim]
          if (marks.size == 0) {
            // well, that's not good
            return grid
          } else if (marks.size == 1) {
            //fill it in
            val value = marks.single()
            grid = grid.fill(x, y, value)

            ///update pencilMarks
            for (subx in 0..grid.dim - 1)
              pencilMarks[subx + y * grid.dim].remove(value)
            for (suby in 0..grid.dim - 1)
              pencilMarks[x + suby * grid.dim].remove(value)
            val blockX = (x / grid.blockSize) * grid.blockSize
            val blockY = (y / grid.blockSize) * grid.blockSize
            for (subx in 0..grid.blockSize - 1) {
              for (suby in 0..grid.blockSize - 1) {
                pencilMarks[blockX + subx + (blockY + suby) * grid.dim].remove(value)
              }
            }
          }
          minOptions = min(minOptions, pencilMarks[x + y*grid.dim].size)
        }
      }
      if (minOptions == 0)
        continue
      assert(minOptions > 1)
      // pick a cell with minOptions options
      for (y in 0..grid.dim-1) {
        for (x in 0..grid.dim-1) {
          val marks = pencilMarks[x + y*grid.dim]
          if (marks.size == minOptions) {
            var value = marks.first()
            var guessGrid = solve(grid.fill(x, y, value))
            if (guessGrid.verify()) {
              return guessGrid
            }
            marks.remove(value)
            continue@loop
          }
        }
      }
      if (!grid.verify())
        println("got confused")
      return grid
    }
  }
}

//class Pair<A, B> (val one: A, val two: B)

/*class ThirdSolver: SudokuSolver() {

  fun checkPairs(g: List<Set<Int>>, callback: (i: Int, r: Set<Int>) -> Unit) {
    for (a in 0..dim-2) {
      if(g[a].size == 2) {
        for (b in a+1..dim-1) {
          if(g[a].equals(g[b])) {
            for (i in )
          }
        }
      }
    }
  }

  override fun solve(grid: SudokuGrid): SudokuGrid {
    var pencilMarks = List(grid.dim * grid.dim) { mutableSetOf<Int>() }
    //fill pencilMarks
    for (y in 0..grid.dim-1) {
      for (x in 0..grid.dim-1) {
        pencilMarks[x + y*grid.dim].addAll(grid.allowed(x, y))
      }
    }

    var grid = grid
    
    loop@ while (true) {
      var minOptions: Int = grid.dim
      for (y in 0..grid.dim-1) {
        for (x in 0..grid.dim-1) {
          if (grid.position(x, y) != null)
            continue
          val marks = pencilMarks[x + y*grid.dim]
          if (marks.size == 0) {
            // well, that's not good
            return grid
          } else if (marks.size == 1) {
            //fill it in
            val value = marks.single()
            grid = grid.fill(x, y, value)

            ///update pencilMarks
            for (subx in 0..grid.dim - 1)
              pencilMarks[subx + y * grid.dim].remove(value)
            for (suby in 0..grid.dim - 1)
              pencilMarks[x + suby * grid.dim].remove(value)
            val blockX = (x / grid.blockSize) * grid.blockSize
            val blockY = (y / grid.blockSize) * grid.blockSize
            for (subx in 0..grid.blockSize - 1) {
              for (suby in 0..grid.blockSize - 1) {
                pencilMarks[blockX + subx + (blockY + suby) * grid.dim].remove(value)
              }
            }
          }
          minOptions = min(minOptions, pencilMarks[x + y*grid.dim].size)
        }
      }
      if (minOptions == 0)
        continue
      assert(minOptions > 1)
      // pick a cell with minOptions options
      for (y in 0..grid.dim-1) {
        for (x in 0..grid.dim-1) {
          val marks = pencilMarks[x + y*grid.dim]
          if (marks.size == minOptions) {
            var value = marks.first()
            var guessGrid = solve(grid.fill(x, y, value))
            if (guessGrid.verify()) {
              return guessGrid
            }
            marks.remove(value)
            continue@loop
          }
        }
      }
      if (!grid.verify())
        println("got confused")
      return grid
    }
  }
}*/

fun assertRun(boolWrap: BoolWrap): Boolean {
  boolWrap.bool = true;
  return true;
}

class BoolWrap(var bool: Boolean)

fun tests() {
  val grid = SudokuGrid(listOf(
      0,   1,  2,  3, 
      10, 11, 12, 13,
      20, 21, 22, 23,
      30, 31, 32, 33
  ))
  assert(grid.row(1) == listOf(10, 11, 12, 13))
  assert(grid.column(1) == listOf(1, 11, 21, 31))
  assert(grid.position(1, 1) == 11)
  assert(grid.block(1, 0) == listOf(2, 3, 12, 13))

  val badGrid1 = SudokuGrid.fromStrings(listOf(
    ".123",
    ".123",
    ".123",
    ".123"
  ))
  assert(!badGrid1.verify())

  
  val badGrid2 = SudokuGrid.fromStrings(listOf(
    "1234",
    "2341",
    "3412",
    "4123"
  ))
  assert(!badGrid2.verify())
  
  val sparseGrid = SudokuGrid.fromStrings(listOf(
    "1.3.",
    ".2..",
    "4...",
    "...4"
  ))
  assert(sparseGrid.allowed(0, 0) == setOf(1))
  assert(sparseGrid.allowed(1, 0) == setOf(4))
  assert(sparseGrid.allowed(3, 1) == setOf(1))
  assert(sparseGrid.allowed(2, 3) == setOf(1, 2))

  // Do asserts run?
  val boolWrap = BoolWrap(false)
  assert(assertRun(boolWrap))
  if (boolWrap.bool) {
    println("Tests passed.")
  } else {
    println("NO TESTS RUN!")
  }
}

fun solve(grid: List<String>) {
  val parsedGrid = SudokuGrid.fromStrings(grid)
  println("PUZZLE:")
  parsedGrid.print()
  var answer1: SudokuGrid? = null
  var answer2: SudokuGrid? = null
  val time1 = measureTimeMillis { answer1 = FirstSolver().solve(parsedGrid) }
  val time2 = measureTimeMillis { answer2 = SecondSolver().solve(parsedGrid) }
  println("\nANSWER 1 (${time1}ms):")
  answer1!!.print()
  if (!answer1!!.verify())
    println("WRONG!")
  println("\nANSWER 2 (${time2}ms):")
  answer2!!.print()
  if (!answer2!!.verify())
    println("WRONG!")
  println("\n\n")
}

fun main() {
  tests()
  solve(listOf(
    ".2..",
    "3...",
    "...1",
    ".12."
  ))
  solve(listOf(
    "1.3.",
    ".2..",
    "4...",
    "...4"
  ))
  solve(listOf(
    "865...4..",
    "9........",
    ".3.86.5.1",
    "..6...34.",
    "..417...5",
    "72.34...6",
    ".8921.76.",
    "....8...2",
    ".1.4.7.3."
  ))
  solve(listOf(
    "72.5.....",
    "5...4.6..",
    ".8.1.....",
    ".....3..9",
    ".43......",
    ".....6.5.",
    "..16..4.7",
    ".....9...",
    ".9.....2."
  ))
  solve(listOf(
    ".......15",
    ".2..6....",
    "......4.8",
    "..3...9..",
    "...1.....",
    ".....8...",
    "15.4.....",
    "....7.3..",
    "8......6."
  ))
  solve(listOf(
    "8........",
    "..36.....",
    ".7..9.2..",
    ".5...7...",
    "....457..",
    "...1...3.",
    "..1....68",
    "..85...1.",
    ".9....4.."
  ))
}
