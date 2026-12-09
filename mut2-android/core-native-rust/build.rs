fn main() {
    uniffi::generate_scaffolding("src/mut2_core.udl").expect("UniFFI scaffolding failed");
}
