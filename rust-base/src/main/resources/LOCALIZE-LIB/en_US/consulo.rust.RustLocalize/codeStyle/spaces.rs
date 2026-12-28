trait Trait0<A, B, T: Trait1<A>> {
    type Output;
}

trait Trait1<T> {}

fn method<A, B, T, C>(value: T) where T: Trait0<A, B, T, Output=C> {}
