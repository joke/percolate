package io.github.joke.percolate.docs.subtype

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page on subtype mapping. The mappers are real source that the ordinary {@code compileTestJava}
 * task compiles.
 */
@Tag('integration')
class SubtypeMappingDocExampleSpec extends Specification {

    def pets = new PetMapperImpl()
    def vehicles = new VehicleMapperImpl()

    def 'each subtype takes its branch, also as an element'() {
        expect:
        pets.map(new DogDto('rex')) instanceof Dog
        pets.all([new CatDto('tom'), new DogDto('rex')])*.class == [Cat, Dog]
        pets.map(new CatDto('tom')).name == 'tom'
    }

    def 'a value without a branch takes what the method declares'() {
        expect:
        vehicles.map(new Truck('a', 3)).load == 3
        vehicles.map(new Vehicle('b')).plate == 'unknown'
        vehicles.describe(new Vehicle('b')).plate == 'b'
        vehicles.describe(new Truck('a', 3)) instanceof TruckView
    }
}
