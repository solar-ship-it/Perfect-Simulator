package com.example.simulation

import kotlin.math.*

data class Complex(val re: Double, val im: Double) {
    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Complex): Complex {
        val d = o.re * o.re + o.im * o.im
        if (d < 1e-30) return Complex(0.0, 0.0)
        return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    fun abs(): Double = hypot(re, im)
    fun phaseDeg(): Double = atan2(im, re) * 180.0 / PI
}

data class FftSpectrum(
    val frequenciesHz: List<Double>,
    val magnitudes: List<Double>,
    val fundamentalHz: Double,
    val thdPercent: Double
)

object LinearAlgebra {

    /**
     * Solves A * x = b via Gaussian elimination with scaled partial pivoting.
     * Returns null if matrix is singular.
     */
    fun solveReal(aIn: Array<DoubleArray>, bIn: DoubleArray): DoubleArray? {
        val n = bIn.size
        if (n == 0) return DoubleArray(0)
        val a = Array(n) { i -> aIn[i].copyOf() }
        val b = bIn.copyOf()

        for (k in 0 until n) {
            var pivotRow = k
            var maxVal = abs(a[k][k])
            for (i in k + 1 until n) {
                val v = abs(a[i][k])
                if (v > maxVal) {
                    maxVal = v
                    pivotRow = i
                }
            }
            if (maxVal < 1e-15) {
                // Add minimal Gmin diagonal regularization if nearly singular
                a[k][k] += 1e-12
                if (abs(a[k][k]) < 1e-15) return null
            }
            if (pivotRow != k) {
                val tmpRow = a[k]; a[k] = a[pivotRow]; a[pivotRow] = tmpRow
                val tmpB = b[k]; b[k] = b[pivotRow]; b[pivotRow] = tmpB
            }

            val diag = a[k][k]
            for (i in k + 1 until n) {
                val factor = a[i][k] / diag
                if (factor != 0.0) {
                    a[i][k] = 0.0
                    for (j in k + 1 until n) {
                        a[i][j] -= factor * a[k][j]
                    }
                    b[i] -= factor * b[k]
                }
            }
        }

        val x = DoubleArray(n)
        for (i in n - 1 downTo 0) {
            var sum = b[i]
            for (j in i + 1 until n) {
                sum -= a[i][j] * x[j]
            }
            val d = a[i][i]
            if (abs(d) < 1e-18 || d.isNaN() || sum.isNaN()) return null
            x[i] = sum / d
        }
        return x
    }

    /**
     * Solves complex linear system (A * x = b) for AC Phasor MNA.
     */
    fun solveComplex(aIn: Array<Array<Complex>>, bIn: Array<Complex>): Array<Complex>? {
        val n = bIn.size
        if (n == 0) return emptyArray()
        val a = Array(n) { i -> Array(n) { j -> aIn[i][j] } }
        val b = Array(n) { i -> bIn[i] }

        for (k in 0 until n) {
            var pivotRow = k
            var maxVal = a[k][k].abs()
            for (i in k + 1 until n) {
                val v = a[i][k].abs()
                if (v > maxVal) {
                    maxVal = v
                    pivotRow = i
                }
            }
            if (maxVal < 1e-15) {
                a[k][k] = a[k][k] + Complex(1e-12, 0.0)
            }
            if (pivotRow != k) {
                val tmpRow = a[k]; a[k] = a[pivotRow]; a[pivotRow] = tmpRow
                val tmpB = b[k]; b[k] = b[pivotRow]; b[pivotRow] = tmpB
            }
            val diag = a[k][k]
            for (i in k + 1 until n) {
                val factor = a[i][k] / diag
                if (factor.abs() > 0.0) {
                    a[i][k] = Complex(0.0, 0.0)
                    for (j in k + 1 until n) {
                        a[i][j] = a[i][j] - (factor * a[k][j])
                    }
                    b[i] = b[i] - (factor * b[k])
                }
            }
        }

        val x = Array(n) { Complex(0.0, 0.0) }
        for (i in n - 1 downTo 0) {
            var sum = b[i]
            for (j in i + 1 until n) {
                sum = sum - (a[i][j] * x[j])
            }
            x[i] = sum / a[i][i]
        }
        return x
    }

    /**
     * Radix-2 Cooley-Tukey FFT for oscilloscope harmonic spectrum & THD% calculation.
     */
    fun computeFft(samples: List<Double>, sampleRateHz: Double): FftSpectrum {
        if (samples.size < 8 || sampleRateHz <= 0.0) {
            return FftSpectrum(emptyList(), emptyList(), 0.0, 0.0)
        }
        var n = 1
        while (n * 2 <= samples.size && n < 1024) n *= 2
        val re = DoubleArray(n) { samples[it] }
        val im = DoubleArray(n)

        // Subtract DC mean for AC harmonic spectrum, keep DC at bin 0 separately
        val mean = re.average()
        val windowRe = DoubleArray(n) { i ->
            val hann = 0.5 * (1.0 - cos(2.0 * PI * i / (n - 1)))
            (re[i] - mean) * hann * 2.0
        }

        // Bit reversal
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = windowRe[i]; windowRe[i] = windowRe[j]; windowRe[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenRe = cos(ang)
            val wLenIm = sin(ang)
            for (i in 0 until n step len) {
                var wRe = 1.0
                var wIm = 0.0
                for (k in 0 until len / 2) {
                    val uRe = windowRe[i + k]
                    val uIm = im[i + k]
                    val vRe = windowRe[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = windowRe[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    windowRe[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    windowRe[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
            }
            len = len shl 1
        }

        val half = n / 2
        val freqs = ArrayList<Double>(half)
        val mags = ArrayList<Double>(half)
        var maxBin = 1
        var maxMag = 0.0
        for (k in 0 until half) {
            val freq = k * sampleRateHz / n
            val mag = if (k == 0) abs(mean) else 2.0 * hypot(windowRe[k], im[k]) / n
            freqs.add(freq)
            mags.add(mag)
            if (k >= 1 && mag > maxMag) {
                maxMag = mag
                maxBin = k
            }
        }

        val fundHz = if (maxMag > 1e-6) freqs[maxBin] else 0.0
        var harmonicSqSum = 0.0
        if (maxMag > 1e-6) {
            for (h in 2..15) {
                val bin = maxBin * h
                if (bin < half) {
                    val m = mags[bin]
                    harmonicSqSum += m * m
                }
            }
        }
        val thd = if (maxMag > 1e-6) (sqrt(harmonicSqSum) / maxMag) * 100.0 else 0.0

        return FftSpectrum(freqs, mags, fundHz, thd)
    }
}
