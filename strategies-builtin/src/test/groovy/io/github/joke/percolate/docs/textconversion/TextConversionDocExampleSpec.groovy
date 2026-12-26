package io.github.joke.percolate.docs.textconversion

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page about the conversions of texts and numbers. {@code ProductImportMapper} is real source
 * compiled by the ordinary {@code compileTestJava} task through the real starter.
 */
@Tag('integration')
class TextConversionDocExampleSpec extends Specification {

    private static final String ID = '123e4567-e89b-12d3-a456-426614174000'

    def 'the texts of a row become values and texts again'() {
        def mapper = new ProductImportMapperImpl()

        when:
        def product = mapper.read(new ProductRow(" ${ID} ", '3', '12.50', 'ACTIVE', 'de-DE'))
        def row = mapper.write(product)

        then:
        0 * _

        expect:
        verifyAll(product) {
            id == UUID.fromString(ID)
            quantity == 3
            price == 12.50G
            status == Status.ACTIVE
            language == Locale.GERMANY
        }
        verifyAll(row) {
            id == ID
            quantity == '3'
            price == '12.50'
            status == 'ACTIVE'
            language == 'de-DE'
        }
    }

    def 'a wrong text throws'() {
        when:
        new ProductImportMapperImpl().read(new ProductRow(ID, 'three', '12.50', 'ACTIVE', 'de-DE'))

        then:
        thrown(NumberFormatException)
        0 * _
    }

    def 'numbers feed BigInteger and BigDecimal'() {
        when:
        def total = new ProductImportMapperImpl().total(new StockCount(3, 0.1f))

        then:
        0 * _

        expect:
        total.items == 3G
        total.weight.toString() == '0.1'
    }
}
