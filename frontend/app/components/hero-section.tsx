"use client";

import React, { useState, useEffect, useCallback } from "react";
import Image from "next/image";
import Link from "next/link";
import { ChevronLeft, ChevronRight, ArrowRight } from "lucide-react";
import { HERO_SLIDES } from "../data/mock-data";

export default function HeroSection() {
  const [currentSlide, setCurrentSlide] = useState(0);
  const [isHovered, setIsHovered] = useState(false);

  const totalSlides = HERO_SLIDES.length;

  const nextSlide = useCallback(() => {
    setCurrentSlide((prev) => (prev + 1) % totalSlides);
  }, [totalSlides]);

  const prevSlide = useCallback(() => {
    setCurrentSlide((prev) => (prev - 1 + totalSlides) % totalSlides);
  }, [totalSlides]);

  useEffect(() => {
    if (isHovered) return;
    const interval = setInterval(() => {
      nextSlide();
    }, 5000);
    return () => clearInterval(interval);
  }, [isHovered, nextSlide]);

  const slide = HERO_SLIDES[currentSlide];

  return (
    <section
      className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8 pt-5 pb-8"
      onMouseEnter={() => setIsHovered(true)}
      onMouseLeave={() => setIsHovered(false)}
      aria-label="Promotional banner carousel"
    >
      <div
        className={`relative overflow-hidden rounded-2xl bg-gradient-to-r ${slide.bgGradient} border border-sky-100/80 shadow-xs transition-all duration-500`}
      >
        {/* Navigation Arrows */}
        <button
          type="button"
          onClick={prevSlide}
          aria-label="Previous slide"
          className="absolute left-3 sm:left-4 top-1/2 -translate-y-1/2 z-20 flex h-9 w-9 items-center justify-center rounded-full bg-white/90 text-slate-700 shadow-md backdrop-blur-xs transition hover:bg-white hover:scale-105 active:scale-95 cursor-pointer"
        >
          <ChevronLeft className="h-5 w-5" />
        </button>

        <button
          type="button"
          onClick={nextSlide}
          aria-label="Next slide"
          className="absolute right-3 sm:right-4 top-1/2 -translate-y-1/2 z-20 flex h-9 w-9 items-center justify-center rounded-full bg-white/90 text-slate-700 shadow-md backdrop-blur-xs transition hover:bg-white hover:scale-105 active:scale-95 cursor-pointer"
        >
          <ChevronRight className="h-5 w-5" />
        </button>

        {/* Slide Content Grid */}
        <div className="grid grid-cols-1 items-center gap-6 px-8 py-10 sm:px-14 sm:py-14 md:grid-cols-12 md:py-16">
          {/* Left Text Content */}
          <div className="md:col-span-6 z-10 space-y-4 text-center md:text-left">
            <span className="inline-block text-xs font-bold uppercase tracking-wider text-slate-600 bg-white/70 backdrop-blur-xs px-3 py-1 rounded-full shadow-2xs">
              {slide.tag}
            </span>

            <h1 className="text-3xl font-extrabold tracking-tight text-slate-900 sm:text-4xl lg:text-5xl leading-tight sm:leading-tight">
              {slide.title.split("\n").map((line, idx) => (
                <span key={idx} className="block">
                  {line}
                </span>
              ))}
            </h1>

            <p className="text-base font-medium text-slate-600 sm:text-lg">
              {slide.subtitle}
            </p>

            <div className="pt-2">
              <Link
                href={slide.ctaLink}
                className="inline-flex items-center gap-2 rounded-full bg-[#0c1427] px-6 py-3 text-sm font-semibold text-white shadow-md transition-all hover:bg-slate-800 hover:gap-3 cursor-pointer"
              >
                <span>{slide.ctaText}</span>
                <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
          </div>

          {/* Right Gadgets Composition Image */}
          <div className="md:col-span-6 relative flex items-center justify-center">
            {currentSlide === 0 ? (
              // Replicating the exact multi-gadget showcase from the screenshot
              <div className="relative flex items-center justify-center w-full max-w-lg min-h-[220px] sm:min-h-[260px]">
                {/* Headphones */}
                <div className="relative z-10 -mr-6 sm:-mr-8 w-24 sm:w-36 h-28 sm:h-40 shrink-0 transform -rotate-6 transition-transform hover:scale-105">
                  <Image
                    src={slide.images.headphones || ""}
                    alt="Headphones"
                    fill
                    className="object-contain drop-shadow-lg rounded-xl"
                    sizes="(max-width: 640px) 100px, 140px"
                  />
                </div>

                {/* Smartphone */}
                <div className="relative z-20 -mr-4 sm:-mr-6 w-20 sm:w-28 h-32 sm:h-44 shrink-0 transform rotate-3 transition-transform hover:scale-105">
                  <Image
                    src={slide.images.phone || ""}
                    alt="Smartphone"
                    fill
                    className="object-contain drop-shadow-xl rounded-xl"
                    sizes="(max-width: 640px) 80px, 110px"
                  />
                </div>

                {/* Smartwatch */}
                <div className="relative z-30 -mr-3 sm:-mr-5 w-16 sm:w-24 h-24 sm:h-36 shrink-0 transition-transform hover:scale-105">
                  <Image
                    src={slide.images.watch || ""}
                    alt="Smartwatch"
                    fill
                    className="object-contain drop-shadow-md rounded-xl"
                    sizes="(max-width: 640px) 70px, 100px"
                  />
                </div>

                {/* Laptop */}
                <div className="relative z-10 w-40 sm:w-56 h-28 sm:h-40 shrink-0 transition-transform hover:scale-105">
                  <Image
                    src={slide.images.laptop || ""}
                    alt="Laptop"
                    fill
                    className="object-contain drop-shadow-xl rounded-xl"
                    sizes="(max-width: 640px) 160px, 220px"
                  />
                </div>
              </div>
            ) : (
              // Alternate slide view
              <div className="relative w-full max-w-md h-56 sm:h-72 rounded-2xl overflow-hidden shadow-lg">
                <Image
                  src={slide.images.laptop || ""}
                  alt="Featured Collection"
                  fill
                  className="object-cover"
                  sizes="(max-width: 768px) 100vw, 450px"
                />
              </div>
            )}
          </div>
        </div>

        {/* Carousel Dots */}
        <div className="absolute bottom-3 left-1/2 -translate-x-1/2 z-20 flex items-center gap-1.5 py-1">
          {HERO_SLIDES.map((_, idx) => (
            <button
              key={idx}
              type="button"
              onClick={() => setCurrentSlide(idx)}
              aria-label={`Go to slide ${idx + 1}`}
              className={`h-2 rounded-full transition-all duration-300 ${
                currentSlide === idx
                  ? "w-6 bg-slate-800"
                  : "w-2 bg-slate-300 hover:bg-slate-400"
              }`}
            />
          ))}
        </div>
      </div>
    </section>
  );
}
