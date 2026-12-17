#![forbid(unsafe_code)]

mod period;
mod types;

pub use period::*;
pub use types::*;

uniffi::setup_scaffolding!();
